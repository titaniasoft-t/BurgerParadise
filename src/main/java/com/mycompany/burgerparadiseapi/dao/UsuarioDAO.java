package com.mycompany.burgerparadiseapi.dao;

import com.mycompany.burgerparadiseapi.config.ConexionDB;
import com.mycompany.burgerparadiseapi.model.Usuario;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class UsuarioDAO {

    public Usuario buscarActivoPorCorreo(String correo) throws SQLException {
        String sql = "SELECT id_usuario, nombre, correo, password_hash, id_rol, estado "
                   + "FROM usuarios WHERE correo = ? AND estado = 1";

        try (Connection conn = ConexionDB.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, correo);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Usuario u = new Usuario();
                    u.setIdUsuario(rs.getInt("id_usuario"));
                    u.setNombre(rs.getString("nombre"));
                    u.setCorreo(rs.getString("correo"));
                    u.setPasswordHash(rs.getString("password_hash"));
                    u.setIdRol(rs.getInt("id_rol"));
                    u.setEstado(rs.getInt("estado"));
                    return u;
                }
            }
        }
        return null;
    }

    public static void main(String[] args) {
        UsuarioDAO dao = new UsuarioDAO();
        try {
            Usuario u = dao.buscarActivoPorCorreo("admin@burgerparadise.local");
            if (u != null) {
                System.out.println("Usuario encontrado: " + u.getNombre() + " | Rol ID: " + u.getIdRol());
            } else {
                System.out.println("Usuario no encontrado o inactivo.");
            }
        } catch (SQLException e) {
            System.err.println("Error en UsuarioDAO: " + e.getMessage());
        }
    }
}