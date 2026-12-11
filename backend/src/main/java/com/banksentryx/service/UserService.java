package com.banksentryx.service;

import com.banksentryx.domain.User;
import com.banksentryx.dto.Dtos;
import com.banksentryx.engine.AuditLogger;
import com.banksentryx.repository.UserRepository;
import com.banksentryx.security.TenantContext;
import com.banksentryx.security.AuthUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Objects;

@Service
public class UserService {

    private final UserRepository repo;
    private final PasswordEncoder encoder;
    private final AuditLogger audit;

    public UserService(UserRepository repo, PasswordEncoder encoder, AuditLogger audit) {
        this.repo = repo;
        this.encoder = encoder;
        this.audit = audit;
    }

    public List<Dtos.UserDto> list() {
        Long tid = TenantContext.requireTenantId();
        boolean isSuper = TenantContext.require().isSuperAdmin();
        return (isSuper ? repo.findAll() : repo.findByTenantId(tid))
                .stream().map(this::toDto).toList();
    }

    public Dtos.UserDto get(Long id) {
        return toDto(findOwned(id));
    }

    @Transactional
    public Dtos.UserDto create(Dtos.UserRequest req) {
        Long tid = TenantContext.requireTenantId();
        if (req.username() == null || req.username().isBlank() || req.password() == null || req.password().length() < 12) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "กรอกชื่อผู้ใช้และรหัสผ่านอย่างน้อย 12 ตัวอักษร");
        }
        validateRole(req.role());
        if ("SUPER_ADMIN".equals(req.role()) && !TenantContext.require().isSuperAdmin()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "ไม่มีสิทธิ์สร้างผู้ดูแลแพลตฟอร์ม");
        }
        if (repo.findByUsername(req.username()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ชื่อผู้ใช้ซ้ำ");
        }
        User u = User.builder()
                .tenantId(tid)
                .username(req.username())
                .passwordHash(encoder.encode(req.password()))
                .email(req.email())
                .displayName(req.displayName())
                .role(req.role() == null ? "SOC_ANALYST" : req.role())
                .active(req.active() == null ? true : req.active())
                .build();
        u = repo.save(u);
        audit.log(TenantContext.actorName(), "USER_CREATE", "user", String.valueOf(u.getId()), java.util.Map.of("username", u.getUsername(), "role", u.getRole()));
        return toDto(u);
    }

    @Transactional
    public Dtos.UserDto update(Long id, Dtos.UserRequest req) {
        User u = findOwned(id);
        AuthUser actor = TenantContext.require();
        if (actor.userId().equals(id) && Boolean.FALSE.equals(req.active())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ไม่สามารถปิดบัญชีที่กำลังใช้อยู่ได้");
        }
        if (req.role() != null) {
            validateRole(req.role());
            if (!actor.isSuperAdmin() && "SUPER_ADMIN".equals(req.role())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "ไม่มีสิทธิ์กำหนดบทบาทผู้ดูแลแพลตฟอร์ม");
            }
        }
        if (req.email() != null) u.setEmail(req.email());
        if (req.displayName() != null) u.setDisplayName(req.displayName());
        if (req.role() != null) u.setRole(req.role());
        if (req.active() != null) u.setActive(req.active());
        if (req.password() != null && !req.password().isBlank()) u.setPasswordHash(encoder.encode(req.password()));
        u = repo.save(u);
        audit.log(TenantContext.actorName(), "USER_UPDATE", "user", String.valueOf(u.getId()), java.util.Map.of("username", u.getUsername()));
        return toDto(u);
    }

    @Transactional
    public void delete(Long id) {
        User u = findOwned(id);
        if (Objects.equals(TenantContext.require().userId(), id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "ไม่สามารถลบบัญชีที่กำลังใช้อยู่ได้");
        }
        repo.delete(u);
        audit.log(TenantContext.actorName(), "USER_DELETE", "user", String.valueOf(id), java.util.Map.of());
    }

    private User findOwned(Long id) {
        User u = repo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบผู้ใช้"));
        AuthUser actor = TenantContext.require();
        if (!actor.isSuperAdmin() && !Objects.equals(actor.tenantId(), u.getTenantId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบผู้ใช้");
        }
        return u;
    }

    private void validateRole(String role) {
        if (role == null) return;
        if (!List.of("TENANT_ADMIN", "SOC_ANALYST", "FRAUD_ANALYST", "AML_INVESTIGATOR", "COMPLIANCE_AUDITOR", "SUPER_ADMIN").contains(role)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "บทบาทผู้ใช้ไม่ถูกต้อง");
        }
    }

    public Dtos.UserDto toDto(User u) {
        return new Dtos.UserDto(u.getId(), u.getTenantId(), u.getUsername(), u.getEmail(),
                u.getDisplayName(), u.getRole(), u.getActive(), u.getCreatedAt());
    }
}
