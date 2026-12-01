package com.meet.dispatch.service;

import com.meet.dispatch.dto.AuthResponse;
import com.meet.dispatch.dto.LoginRequest;
import com.meet.dispatch.dto.RegisterRequest;
import com.meet.dispatch.entity.Seller;
import com.meet.dispatch.exception.DuplicateResourceException;
import com.meet.dispatch.repository.SellerRepository;
import com.meet.dispatch.security.JwtService;
import com.meet.dispatch.security.SellerPrincipal;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final SellerRepository sellerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;

    public AuthService(
            SellerRepository sellerRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuthenticationManager authenticationManager) {
        this.sellerRepository = sellerRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.authenticationManager = authenticationManager;
    }

    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();

        if (sellerRepository.existsByEmail(normalizedEmail)) {
            throw new DuplicateResourceException("A seller account already exists with email: " + normalizedEmail);
        }

        Seller seller = new Seller(
                request.businessName().trim(),
                normalizedEmail,
                passwordEncoder.encode(request.password())
        );

        Seller savedSeller = sellerRepository.save(seller);
        SellerPrincipal principal = new SellerPrincipal(savedSeller);
        String token = jwtService.generateToken(principal);

        return new AuthResponse(token, "Bearer", savedSeller.getId(), savedSeller.getBusinessName(), savedSeller.getEmail());
    }

    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();

        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedEmail, request.password())
        );

        SellerPrincipal principal = (SellerPrincipal) authentication.getPrincipal();
        String token = jwtService.generateToken(principal);

        return new AuthResponse(token, "Bearer", principal.getSellerId(), principal.getBusinessName(), principal.getEmail());
    }
}