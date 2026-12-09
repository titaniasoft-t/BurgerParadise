package com.mycompany.burgerparadiseapi.dao;

import com.mycompany.burgerparadiseapi.config.ConexionDB;
import com.mycompany.burgerparadiseapi.model.Producto;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class ProductoDAO {

    public boolean precioEsValido(BigDecimal precio) {
        return precio != null && precio.compareTo(BigDecimal.ZERO) > 0;
    }

    public List<Producto> listarDisponibles() throws SQLException {
        List<Producto> lista = new ArrayList<>();
        String sql = "SELECT id_producto, nombre, categoria, precio_unit, stock_actual, activo "
                   + "FROM productos WHERE activo = 1 AND stock_actual > 0 ORDER BY id_producto";

        try (Connection conn = ConexionDB.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                Producto p = new Producto();
                p.setIdProducto(rs.getInt("id_producto"));
                p.setNombre(rs.getString("nombre"));
                p.setCategoria(rs.getString("categoria"));
                p.setPrecioUnit(rs.getBigDecimal("precio_unit"));
                p.setStockActual(rs.getInt("stock_actual"));
                p.setActivo(rs.getInt("activo"));
                lista.add(p);
            }
        }
        return lista;
    }

    public static void main(String[] args) {
        ProductoDAO dao = new ProductoDAO();
        try {
            List<Producto> productos = dao.listarDisponibles();
            System.out.println("Productos disponibles: " + productos.size());
            for (Producto p : productos) {
                System.out.println("- " + p.getNombre() + " | $" + p.getPrecioUnit() + " | Stock: " + p.getStockActual());
            }
        } catch (SQLException e) {
            System.err.println("Error al listar productos: " + e.getMessage());
        }
    }
}