# BurgerParadiseAPI

Sistema backend y punto de venta (POS) en mostrador para **Burger Paradise**, desarrollado en **Java** (Maven) con **Apache NetBeans 29**, **MySQL Server 8.0**, **Gson**, **JUnit 4** y servidor HTTP embebido (`HttpServer`).

## Arquitectura
- `config`: `ConexionDB` (conexión JDBC a `db_burger_paradise`).
- `model`: `Usuario`, `Producto`, `DetallePedido`.
- `dao`: `UsuarioDAO`, `ProductoDAO`, `PedidoDAO` (registro transaccional de pedidos con `commit` y `rollback` ante falta de stock).
- `api`: `ApiServer` en `http://localhost:8080` con interfaz POS web de mostrador y endpoints `/api/login`, `/api/productos` y `/api/pedidos`.
- `sql`: `menu_burger_paradise.sql` con el catálogo y precios de la carta.
- `test`: `PedidoDAOTest` con pruebas unitarias en JUnit 4.

## Ejecución
1. Ejecutar el script `sql/menu_burger_paradise.sql` en MySQL Server 8.0 (`db_burger_paradise`).
2. Ejecutar `ApiServer.java` desde Apache NetBeans 29.
3. Abrir `http://localhost:8080` en el navegador para operar el punto de venta o probar los endpoints en Postman.
