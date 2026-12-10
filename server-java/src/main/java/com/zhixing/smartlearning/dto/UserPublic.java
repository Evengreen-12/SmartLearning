package com.zhixing.smartlearning.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.zhixing.smartlearning.model.User;

/**
 * 用户公开信息：绝不包含 password_hash 等敏感字段。
 */
public record UserPublic(
        @JsonProperty("id") long id,
        @JsonProperty("username") String username,
        @JsonProperty("display_name") String displayName,
        @JsonProperty("email") String email,
        @JsonProperty("role") String role,
        @JsonProperty("avatar_url") String avatarUrl) {

    public static UserPublic from(User user) {
        return new UserPublic(user.id(), user.username(), user.displayName(),
                user.email(), user.role(), user.avatarUrl());
    }
}
