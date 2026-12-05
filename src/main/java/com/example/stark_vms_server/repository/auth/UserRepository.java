package com.example.stark_vms_server.repository.auth;

import com.example.stark_vms_server.entity.auth.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, String> {
}
