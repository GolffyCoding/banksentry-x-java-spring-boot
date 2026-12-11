package com.banksentryx.controller;

import com.banksentryx.dto.Dtos;
import com.banksentryx.service.AuthService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/login")
    public Dtos.AuthResponse login(@RequestBody Dtos.LoginRequest req) {
        return auth.login(req);
    }

    @GetMapping("/me")
    public Dtos.UserView me() {
        return auth.currentUser();
    }

    @PutMapping("/profile")
    public Dtos.UserView updateProfile(@RequestBody Dtos.ProfileUpdateRequest req) {
        return auth.updateProfile(req);
    }

    @PostMapping("/password")
    public Dtos.ApiError changePassword(@RequestBody Dtos.ChangePasswordRequest req) {
        auth.changePassword(req);
        return new Dtos.ApiError("ok", "เปลี่ยนรหัสผ่านสำเร็จ", null, java.time.Instant.now());
    }

    /**
     * Server-side logout (H-02): revokes the bearer token so it can no longer be used
     * even before its natural expiry. The client should still discard its copy.
     */
    @PostMapping("/logout")
    public Dtos.ApiError logout(@RequestHeader(value = "Authorization", required = false) String header) {
        String token = null;
        if (header != null && header.startsWith("Bearer ")) {
            token = header.substring(7);
        }
        if (token != null) {
            auth.logout(token);
        }
        return new Dtos.ApiError("ok", "ออกจากระบบสำเร็จ — token ถูกเพิกถอนฝั่งเซิร์ฟเวอร์ (โปรดลบ token ฝั่ง client ด้วย)",
                null, java.time.Instant.now());
    }
}
