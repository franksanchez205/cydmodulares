package com.cydmodulares.platform.auth.service;

import com.cydmodulares.platform.auth.dto.LoginRequest;
import com.cydmodulares.platform.auth.dto.LoginResponse;
import com.cydmodulares.platform.shared.security.JwtService;
import com.cydmodulares.platform.users.model.Usuario;
import com.cydmodulares.platform.users.repository.UsuarioRepository;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UsuarioRepository usuarioRepository;

    public AuthService(AuthenticationManager authenticationManager, JwtService jwtService, UsuarioRepository usuarioRepository) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.usuarioRepository = usuarioRepository;
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.usuario(), request.password())
            );
        } catch (DisabledException ex) {
            throw new BadCredentialsException("Usuario inactivo");
        }

        UserDetails principal = (UserDetails) authentication.getPrincipal();
        Usuario usuario = usuarioRepository.findByUsuario(principal.getUsername())
                .orElseThrow(() -> new BadCredentialsException("Credenciales inválidas"));

        if (usuario.getEstado() == null || usuario.getEstado() != 1) {
            throw new BadCredentialsException("Usuario inactivo");
        }

        usuario.setUltimoLogin(LocalDateTime.now());
        usuarioRepository.save(usuario);

        String token = jwtService.generateToken(principal);
        return new LoginResponse(token, usuario.getUsuario(), usuario.getPerfil().name(), usuario.getNombre());
    }
}
