package com.cydmodulares.platform.users.service;

import com.cydmodulares.platform.shared.error.ConflictException;
import com.cydmodulares.platform.shared.error.NotFoundException;
import com.cydmodulares.platform.users.dto.UsuarioRequest;
import com.cydmodulares.platform.users.dto.UsuarioResponse;
import com.cydmodulares.platform.users.dto.UsuarioUpdateRequest;
import com.cydmodulares.platform.users.model.Perfil;
import com.cydmodulares.platform.users.model.Usuario;
import com.cydmodulares.platform.users.repository.UsuarioRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class UsuarioService {

    private static final int ACTIVO = 1;
    private static final int INACTIVO = 0;

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public UsuarioService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponse> listar() {
        return usuarioRepository.findAll().stream()
                .map(UsuarioResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public UsuarioResponse obtener(Long id) {
        return UsuarioResponse.from(buscar(id));
    }

    @Transactional
    public UsuarioResponse crear(UsuarioRequest request) {
        String username = request.usuario().trim();
        if (usuarioRepository.existsByUsuario(username)) {
            throw new ConflictException("El usuario ya existe");
        }
        String email = normalizarEmail(request.email());
        if (usuarioRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("El correo ya está registrado");
        }

        Usuario usuario = new Usuario();
        usuario.setNombre(request.nombre().trim());
        usuario.setUsuario(username);
        usuario.setEmail(email);
        usuario.setPassword(passwordEncoder.encode(request.password()));
        usuario.setPerfil(request.perfil());
        usuario.setEstado(ACTIVO);

        return UsuarioResponse.from(usuarioRepository.save(usuario));
    }

    @Transactional
    public UsuarioResponse actualizar(Long id, UsuarioUpdateRequest request) {
        Usuario usuario = buscar(id);
        usuario.setNombre(request.nombre().trim());
        usuario.setPerfil(request.perfil());

        if (request.email() != null) {
            String email = request.email().isBlank() ? null : normalizarEmail(request.email());
            if (email != null && usuarioRepository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
                throw new ConflictException("El correo ya está registrado");
            }
            usuario.setEmail(email);
        }

        if (request.password() != null && !request.password().isBlank()) {
            usuario.setPassword(passwordEncoder.encode(request.password()));
        }

        return UsuarioResponse.from(usuarioRepository.save(usuario));
    }

    @Transactional
    public UsuarioResponse cambiarEstado(Long id, Integer estado, String usuarioAutenticado) {
        Usuario usuario = buscar(id);

        if (usuario.getUsuario().equals(usuarioAutenticado) && estado == INACTIVO) {
            throw new ConflictException("No puedes desactivar tu propia cuenta");
        }
        if (usuario.getPerfil() == Perfil.ADMINISTRADOR && estado == INACTIVO) {
            asegurarAdministradorActivoRestante(usuario);
        }

        usuario.setEstado(estado == ACTIVO ? ACTIVO : INACTIVO);
        return UsuarioResponse.from(usuarioRepository.save(usuario));
    }

    /**
     * Baja lógica: el usuario no se borra para no romper la auditoría de ventas
     * y correos. Queda inactivo y no puede autenticarse.
     */
    @Transactional
    public void eliminar(Long id, String usuarioAutenticado) {
        cambiarEstado(id, INACTIVO, usuarioAutenticado);
    }

    private void asegurarAdministradorActivoRestante(Usuario usuario) {
        long administradoresActivos = usuarioRepository.findAll().stream()
                .filter(u -> u.getPerfil() == Perfil.ADMINISTRADOR)
                .filter(u -> u.getEstado() != null && u.getEstado() == ACTIVO)
                .filter(u -> !u.getId().equals(usuario.getId()))
                .count();
        if (administradoresActivos == 0) {
            throw new ConflictException("Debe quedar al menos un administrador activo");
        }
    }

    private Usuario buscar(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Usuario no encontrado"));
    }

    private String normalizarEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
