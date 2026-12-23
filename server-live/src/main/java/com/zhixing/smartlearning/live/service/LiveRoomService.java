package com.zhixing.smartlearning.live.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhixing.smartlearning.live.common.ApiException;
import com.zhixing.smartlearning.live.config.ZegoProperties;
import com.zhixing.smartlearning.live.dto.CreateLiveRoomRequest;
import com.zhixing.smartlearning.live.dto.LiveRoomResponse;
import com.zhixing.smartlearning.live.dto.ZegoTokenResponse;
import com.zhixing.smartlearning.live.entity.CourseEntity;
import com.zhixing.smartlearning.live.entity.LiveRoom;
import com.zhixing.smartlearning.live.mapper.CourseMapper;
import com.zhixing.smartlearning.live.mapper.LiveRoomMapper;
import com.zhixing.smartlearning.live.security.AuthUser;
import com.zhixing.smartlearning.live.util.TimeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** 直播间业务服务：创建、列表、查询、开播/结束、生成 ZEGO Token04。 */
@Service
@RequiredArgsConstructor
public class LiveRoomService {

    private final LiveRoomMapper liveRoomMapper;
    private final CourseMapper courseMapper;
    private final CoursePermissionService coursePermissionService;
    private final LiveCohostService liveCohostService;
    private final ZegoToken04Service zegoToken04Service;
    private final ZegoProperties zegoProperties;
    private final ObjectMapper objectMapper;

    @Transactional
    public LiveRoomResponse createRoom(AuthUser user, CreateLiveRoomRequest request) {
        String courseId = request.courseId().trim();
        CourseEntity course = coursePermissionService.requireTeacherOwnsCourse(user, courseId);

        LiveRoom room = new LiveRoom();
        room.setRoomId(generateRoomId());
        room.setCourseId(course.getId());
        room.setTeacherId(user.id());
        room.setTitle(request.title().trim());
        room.setStatus(0);
        room.setCreateTime(TimeUtil.nowUtc());
        liveRoomMapper.insert(room);
        return LiveRoomResponse.from(room, course.getTitle());
    }

    /** 直播间列表：教师查看自己创建的直播间；学生查看已订阅课程的直播间。 */
    public List<LiveRoomResponse> listRooms(AuthUser user, String courseId) {
        LambdaQueryWrapper<LiveRoom> query = new LambdaQueryWrapper<>();
        if (user.isTeacher()) {
            query.eq(LiveRoom::getTeacherId, user.id());
            if (courseId != null && !courseId.isBlank()) {
                query.eq(LiveRoom::getCourseId, courseId.trim());
            }
        } else if (user.isStudent()) {
            List<String> enrolled = coursePermissionService.enrolledCourseIds(user.id());
            if (enrolled.isEmpty()) {
                return List.of();
            }
            if (courseId != null && !courseId.isBlank()) {
                if (!enrolled.contains(courseId.trim())) {
                    return List.of();
                }
                query.eq(LiveRoom::getCourseId, courseId.trim());
            } else {
                query.in(LiveRoom::getCourseId, enrolled);
            }
        } else {
            throw ApiException.forbidden("无权查看直播间列表");
        }
        query.orderByDesc(LiveRoom::getCreateTime);
        List<LiveRoom> rooms = liveRoomMapper.selectList(query);
        return rooms.stream().map(room -> toResponse(room, null)).toList();
    }

    public LiveRoomResponse getRoom(AuthUser user, String roomId) {
        LiveRoom room = findRoomByRoomId(roomId);
        CourseEntity course = coursePermissionService.requireRoomAccess(user, room);
        return LiveRoomResponse.from(room, course != null ? course.getTitle() : room.getCourseId());
    }

    /** 教师开播：status 0 -> 1，写入 start_time。仅授课教师本人可操作。 */
    @Transactional
    public LiveRoomResponse startRoom(AuthUser user, String roomId) {
        LiveRoom room = findRoomByRoomId(roomId);
        CourseEntity course = coursePermissionService.requireRoomAccess(user, room);
        if (!user.isTeacher() || !Objects.equals(room.getTeacherId(), user.id())) {
            throw ApiException.forbidden("仅授课教师可以开播");
        }
        if (room.getStatus() != null && room.getStatus() == 2) {
            throw ApiException.badRequest("直播已结束，无法重新开播");
        }
        if (room.getStatus() == null || room.getStatus() != 1) {
            room.setStatus(1);
            room.setStartTime(TimeUtil.nowUtc());
            room.setEndTime(null);
            liveRoomMapper.updateById(room);
        }
        return LiveRoomResponse.from(room, course != null ? course.getTitle() : room.getCourseId());
    }

    /** 教师结束直播：status 1 -> 2，写入 end_time。仅授课教师本人可操作。 */
    @Transactional
    public LiveRoomResponse endRoom(AuthUser user, String roomId) {
        LiveRoom room = findRoomByRoomId(roomId);
        CourseEntity course = coursePermissionService.requireRoomAccess(user, room);
        if (!user.isTeacher() || !Objects.equals(room.getTeacherId(), user.id())) {
            throw ApiException.forbidden("仅授课教师可以结束直播");
        }
        if (room.getStatus() != null && room.getStatus() == 0) {
            throw ApiException.badRequest("直播尚未开始");
        }
        if (room.getStatus() == null || room.getStatus() != 2) {
            room.setStatus(2);
            room.setEndTime(TimeUtil.nowUtc());
            liveRoomMapper.updateById(room);
        }
        return LiveRoomResponse.from(room, course != null ? course.getTitle() : room.getCourseId());
    }

    /**
     * 生成 ZEGO Token04：
     * - 授课教师：推流权限（privilege 2=1），推自己的直播流；
     * - 已获审批的连麦学生：推流权限，推连麦流 {roomId}_cohost_{userId}；
     * - 其他学生：仅登录/拉流权限。
     */
    public ZegoTokenResponse generateToken(AuthUser user, String roomId, String streamId) {
        LiveRoom room = findRoomByRoomId(roomId);
        coursePermissionService.requireRoomAccess(user, room);

        boolean isOwner = user.isTeacher() && Objects.equals(room.getTeacherId(), user.id());
        boolean cohostApproved = user.isStudent() && liveCohostService.hasApproved(room.getRoomId(), user.id());
        boolean canPublish = isOwner || cohostApproved;
        String zegoUserId = "user_" + user.id();

        Map<String, Object> privilege = new LinkedHashMap<>();
        privilege.put("1", 1); // 登录房间权限
        privilege.put("2", canPublish ? 1 : 0); // 推流权限

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("room_id", room.getRoomId());
        payload.put("privilege", privilege);
        String effectiveStreamId;
        if (cohostApproved) {
            effectiveStreamId = LiveCohostService.streamIdOf(room.getRoomId(), user.id());
        } else if (isOwner && streamId != null && !streamId.isBlank()) {
            effectiveStreamId = streamId.trim();
        } else {
            effectiveStreamId = LiveRoomResponse.streamIdOf(room.getRoomId());
        }
        List<String> streamIds = canPublish ? List.of(effectiveStreamId) : null;
        payload.put("stream_id_list", streamIds);

        String payloadJson;
        try {
            payloadJson = objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw ApiException.serverError("构建 ZEGO Token 载荷失败");
        }

        int effectiveSeconds = zegoProperties.getTokenEffectiveSeconds() > 0
                ? zegoProperties.getTokenEffectiveSeconds() : 3600;
        ZegoToken04Service.ZegoTokenResult result =
                zegoToken04Service.generateToken(zegoUserId, effectiveSeconds, payloadJson);

        return new ZegoTokenResponse(
                zegoProperties.getAppId(),
                room.getRoomId(),
                zegoUserId,
                result.token(),
                effectiveSeconds,
                result.expireEpochSeconds(),
                canPublish
        );
    }

    private LiveRoomResponse toResponse(LiveRoom room, String courseTitle) {
        String title = courseTitle;
        if (title == null) {
            CourseEntity course = courseMapper.selectById(room.getCourseId());
            title = course != null ? course.getTitle() : room.getCourseId();
        }
        return LiveRoomResponse.from(room, title);
    }

    public LiveRoom findRoomByRoomId(String roomId) {
        if (roomId == null || roomId.isBlank()) {
            throw ApiException.badRequest("房间号不能为空");
        }
        LiveRoom room = liveRoomMapper.selectOne(
                new LambdaQueryWrapper<LiveRoom>().eq(LiveRoom::getRoomId, roomId.trim())
        );
        if (room == null) {
            throw ApiException.notFound("直播间不存在");
        }
        return room;
    }

    private String generateRoomId() {
        return "room_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }
}
