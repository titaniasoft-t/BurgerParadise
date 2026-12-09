package com.mycompany.burgerparadiseapi.dao;

import com.mycompany.burgerparadiseapi.config.ConexionDB;
import com.mycompany.burgerparadiseapi.model.DetallePedido;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class PedidoDAO {

    public int registrarPedidoTransaccional(Integer idCliente, int idUsuario, List<DetallePedido> items) throws SQLException {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("El carrito de pedido no puede estar vacío.");
        }

        String sqlStock = "SELECT stock_actual, precio_unit FROM productos WHERE id_producto = ? AND activo = 1 FOR UPDATE";
        String sqlInsertPedido = "INSERT INTO pedidos (id_cliente, id_usuario, total, estado) VALUES (?, ?, ?, 'CONFIRMADO')";
        String sqlInsertDetalle = "INSERT INTO detalle_pedido (id_pedido, id_producto, cantidad, precio_unitario, subtotal) VALUES (?, ?, ?, ?, ?)";
        String sqlDescontarStock = "UPDATE productos SET stock_actual = stock_actual - ? WHERE id_producto = ?";

        Connection conn = null;
        try {
            conn = ConexionDB.getConnection();
            conn.setAutoCommit(false);

            BigDecimal totalPedido = BigDecimal.ZERO;

            // 1. Validar stock y calcular total real desde base de datos
            for (DetallePedido item : items) {
                if (item.getCantidad() <= 0) {
                    throw new IllegalArgumentException("La cantidad debe ser mayor a cero.");
                }
                try (PreparedStatement psStock = conn.prepareStatement(sqlStock)) {
                    psStock.setInt(1, item.getIdProducto());
                    try (ResultSet rs = psStock.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("Producto no encontrado o inactivo: ID " + item.getIdProducto());
                        }
                        int stockDisponible = rs.getInt("stock_actual");
                        BigDecimal precioBD = rs.getBigDecimal("precio_unit");

                        if (stockDisponible < item.getCantidad()) {
                            throw new SQLException("Stock insuficiente para el producto ID " + item.getIdProducto());
                        }
                        item.setPrecioUnitario(precioBD);
                        totalPedido = totalPedido.add(item.getSubtotal());
                    }
                }
            }

            // 2. Insertar cabecera del pedido
            int idPedidoGenerado;
            try (PreparedStatement psPedido = conn.prepareStatement(sqlInsertPedido, Statement.RETURN_GENERATED_KEYS)) {
                if (idCliente != null) {
                    psPedido.setInt(1, idCliente);
                } else {
                    psPedido.setNull(1, Types.INTEGER);
                }
                psPedido.setInt(2, idUsuario);
                psPedido.setBigDecimal(3, totalPedido);
                psPedido.executeUpdate();

                try (ResultSet keys = psPedido.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("No se pudo obtener el ID del pedido generado.");
                    }
                    idPedidoGenerado = keys.getInt(1);
                }
            }

            // 3. Insertar detalles y descontar inventario
            for (DetallePedido item : items) {
                try (PreparedStatement psDet = conn.prepareStatement(sqlInsertDetalle);
                     PreparedStatement psUpd = conn.prepareStatement(sqlDescontarStock)) {

                    psDet.setInt(1, idPedidoGenerado);
                    psDet.setInt(2, item.getIdProducto());
                    psDet.setInt(3, item.getCantidad());
                    psDet.setBigDecimal(4, item.getPrecioUnitario());
                    psDet.setBigDecimal(5, item.getSubtotal());
                    psDet.executeUpdate();

                    psUpd.setInt(1, item.getCantidad());
                    psUpd.setInt(2, item.getIdProducto());
                    psUpd.executeUpdate();
                }
            }

            conn.commit();
            return idPedidoGenerado;

        } catch (Exception e) {
            if (conn != null) {
                conn.rollback();
            }
            if (e instanceof SQLException) {
                throw (SQLException) e;
            }
            throw new SQLException("Error al procesar pedido: " + e.getMessage(), e);
        } finally {
            if (conn != null) {
                conn.setAutoCommit(true);
                conn.close();
            }
        }
    }

    public static void main(String[] args) {
        PedidoDAO dao = new PedidoDAO();
        try {
            List<DetallePedido> carrito = new ArrayList<>();
            carrito.add(new DetallePedido(1, 2, BigDecimal.ZERO)); // 2 Hamburguesas Clásicas
            carrito.add(new DetallePedido(4, 1, BigDecimal.ZERO)); // 1 Gaseosa Personal

            int idPedido = dao.registrarPedidoTransaccional(null, 2, carrito);
            System.out.println("¡Pedido registrado exitosamente! ID Pedido: " + idPedido);
        } catch (SQLException e) {
            System.err.println("Error al registrar pedido: " + e.getMessage());
        }
    }
}