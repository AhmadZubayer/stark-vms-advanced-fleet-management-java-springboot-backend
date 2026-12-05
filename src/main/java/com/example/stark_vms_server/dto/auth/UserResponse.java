package com.example.stark_vms_server.dto.auth;

import com.example.stark_vms_server.entity.auth.User;

public record UserResponse(String userEmail) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getUserEmail());
    }
}
