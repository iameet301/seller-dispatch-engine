package com.meet.dispatch.security;

import com.meet.dispatch.entity.Seller;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

public class SellerPrincipal implements UserDetails {

    private final Long sellerId;
    private final String businessName;
    private final String email;
    private final String passwordHash;
    private final String role;

    public SellerPrincipal(Seller seller) {
        this.sellerId = seller.getId();
        this.businessName = seller.getBusinessName();
        this.email = seller.getEmail();
        this.passwordHash = seller.getPasswordHash();
        this.role = seller.getRole();
    }

    public Long getSellerId() {
        return sellerId;
    }

    public String getBusinessName() {
        return businessName;
    }

    public String getEmail() {
        return email;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority(role));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }
}