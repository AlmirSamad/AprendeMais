package com.example.aprendemais.auth.service;

import com.example.aprendemais.auth.dto.AuthResponse;
import com.example.aprendemais.auth.dto.LoginRequest;
import com.example.aprendemais.auth.dto.RegisterRequest;
import com.example.aprendemais.auth.security.AppUserDetails;
import com.example.aprendemais.auth.security.JwtService;
import com.example.aprendemais.common.exception.BusinessException;
import com.example.aprendemais.student.entity.StudentProfile;
import com.example.aprendemais.student.repository.StudentProfileRepository;
import com.example.aprendemais.user.entity.Role;
import com.example.aprendemais.user.entity.User;
import com.example.aprendemais.user.repository.RoleRepository;
import com.example.aprendemais.user.repository.UserRepository;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository,
                       RoleRepository roleRepository,
                       StudentProfileRepository studentProfileRepository,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       JwtService jwtService) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.studentProfileRepository = studentProfileRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();

        if (userRepository.existsByEmail(email)) {
            throw new BusinessException("E-mail já cadastrado");
        }

        Role studentRole = roleRepository.findByName("STUDENT")
                .orElseThrow(() -> new BusinessException("Role STUDENT não encontrada"));

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setEnabled(true);
        user.getRoles().add(studentRole);

        User savedUser = userRepository.save(user);

        StudentProfile studentProfile = new StudentProfile();
        studentProfile.setDisplayName(request.displayName().trim());
        studentProfile.setUser(savedUser);

        studentProfileRepository.save(studentProfile);

        AppUserDetails userDetails = new AppUserDetails(savedUser);
        String token = jwtService.generateToken(userDetails);

        return buildAuthResponse(savedUser, studentProfile, token);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.email().trim().toLowerCase(),
                        request.password()
                )
        );

        AppUserDetails appUserDetails = (AppUserDetails) authentication.getPrincipal();
        User user = appUserDetails.getUser();

        StudentProfile studentProfile = studentProfileRepository.findByUser_Id(user.getId())
                .orElseThrow(() -> new BusinessException("Perfil do aluno não encontrado"));

        String token = jwtService.generateToken(appUserDetails);

        return buildAuthResponse(user, studentProfile, token);
    }

    private AuthResponse buildAuthResponse(User user, StudentProfile studentProfile, String token) {
        Set<String> roles = user.getRoles()
                .stream()
                .map(Role::getName)
                .collect(Collectors.toSet());

        return new AuthResponse(
                user.getId(),
                user.getEmail(),
                studentProfile.getDisplayName(),
                roles,
                token
        );
    }
}