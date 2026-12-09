package com.mycompany.burgerparadiseapi.dao;

import com.mycompany.burgerparadiseapi.model.DetallePedido;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class PedidoDAOTest {

    @Test(expected = IllegalArgumentException.class)
    public void deberiaFallarSiElCarritoEstaVacio() throws SQLException {
        PedidoDAO dao = new PedidoDAO();
        dao.registrarPedidoTransaccional(null, 2, Collections.emptyList());
    }

    @Test(expected = SQLException.class)
    public void deberiaHacerRollbackSiNoHayStockSuficiente() throws SQLException {
        PedidoDAO dao = new PedidoDAO();
        List<DetallePedido> carritoExcesivo = new ArrayList<>();
        // Solicitar 99999 unidades fuerza fallo de stock y rollback sin alterar inventario
        carritoExcesivo.add(new DetallePedido(1, 99999, BigDecimal.ZERO));
        dao.registrarPedidoTransaccional(null, 2, carritoExcesivo);
    }

    @Test
    public void deberiaCalcularSubtotalCorrectamente() {
        DetallePedido detalle = new DetallePedido(1, 3, new BigDecimal("18000.00"));
        assertEquals(0, new BigDecimal("54000.00").compareTo(detalle.getSubtotal()));
    }
}
