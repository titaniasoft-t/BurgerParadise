package com.mycompany.burgerparadiseapi.api;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mycompany.burgerparadiseapi.dao.PedidoDAO;
import com.mycompany.burgerparadiseapi.dao.ProductoDAO;
import com.mycompany.burgerparadiseapi.dao.UsuarioDAO;
import com.mycompany.burgerparadiseapi.model.DetallePedido;
import com.mycompany.burgerparadiseapi.model.Producto;
import com.mycompany.burgerparadiseapi.model.Usuario;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ApiServer {

    private static final int PORT = 8080;
    private static final Gson gson = new Gson();

    public static void main(String[] args) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);

        // Endpoint 1: Login por correo activo
        server.createContext("/api/login", exchange -> {
            agregarCors(exchange);
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                enviarJson(exchange, 405, Map.of("error", "Metodo no permitido. Use POST."));
                return;
            }
            try {
                String body = leerCuerpo(exchange);
                JsonObject req = gson.fromJson(body, JsonObject.class);
                String correo = req != null && req.has("correo") ? req.get("correo").getAsString().trim() : "";

                if (correo.isEmpty()) {
                    enviarJson(exchange, 400, Map.of("error", "El campo 'correo' es obligatorio."));
                    return;
                }

                UsuarioDAO usuarioDAO = new UsuarioDAO();
                Usuario usuario = usuarioDAO.buscarActivoPorCorreo(correo);

                if (usuario == null) {
                    enviarJson(exchange, 401, Map.of("error", "Usuario no encontrado o inactivo."));
                    return;
                }

                enviarJson(exchange, 200, Map.of(
                        "autenticado", true,
                        "idUsuario", usuario.getIdUsuario(),
                        "nombre", usuario.getNombre(),
                        "correo", usuario.getCorreo(),
                        "idRol", usuario.getIdRol()
                ));
            } catch (Exception e) {
                enviarJson(exchange, 500, Map.of("error", "Error en login: " + e.getMessage()));
            }
        });

        // Endpoint 2: Listar productos disponibles
        server.createContext("/api/productos", exchange -> {
            agregarCors(exchange);
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                enviarJson(exchange, 405, Map.of("error", "Metodo no permitido. Use GET."));
                return;
            }
            try {
                ProductoDAO productoDAO = new ProductoDAO();
                List<Producto> productos = productoDAO.listarDisponibles();
                enviarJson(exchange, 200, productos);
            } catch (Exception e) {
                enviarJson(exchange, 500, Map.of("error", "Error al consultar productos: " + e.getMessage()));
            }
        });

        // Endpoint 3: Registrar pedido transaccional
        server.createContext("/api/pedidos", exchange -> {
            agregarCors(exchange);
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                enviarJson(exchange, 405, Map.of("error", "Metodo no permitido. Use POST."));
                return;
            }
            try {
                String body = leerCuerpo(exchange);
                JsonObject req = gson.fromJson(body, JsonObject.class);

                if (req == null || !req.has("idUsuario") || !req.has("items")) {
                    enviarJson(exchange, 400, Map.of("error", "JSON invalido. Se requiere 'idUsuario' e 'items'."));
                    return;
                }

                Integer idCliente = (req.has("idCliente") && !req.get("idCliente").isJsonNull())
                        ? req.get("idCliente").getAsInt() : null;
                int idUsuario = req.get("idUsuario").getAsInt();

                JsonArray itemsArr = req.getAsJsonArray("items");
                List<DetallePedido> carrito = new ArrayList<>();
                for (JsonElement el : itemsArr) {
                    JsonObject itemObj = el.getAsJsonObject();
                    int idProducto = itemObj.get("idProducto").getAsInt();
                    int cantidad = itemObj.get("cantidad").getAsInt();
                    carrito.add(new DetallePedido(idProducto, cantidad, BigDecimal.ZERO));
                }

                PedidoDAO pedidoDAO = new PedidoDAO();
                int idPedido = pedidoDAO.registrarPedidoTransaccional(idCliente, idUsuario, carrito);

                enviarJson(exchange, 201, Map.of(
                        "mensaje", "Pedido registrado exitosamente",
                        "idPedido", idPedido
                ));
            } catch (IllegalArgumentException e) {
                enviarJson(exchange, 400, Map.of("error", e.getMessage()));
            } catch (Exception e) {
                enviarJson(exchange, 409, Map.of("error", "No se pudo registrar el pedido: " + e.getMessage()));
            }
        });

        // Interfaz web POS en la raiz "/"
        server.createContext("/", exchange -> {
            agregarCors(exchange);
            String html = htmlInterfazPOS();
            byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });

        server.setExecutor(null);
        server.start();
        System.out.println("====================================================");
        System.out.println("Burger Paradise API & POS corriendo en:");
        System.out.println("http://localhost:" + PORT);
        System.out.println("Endpoints:");
        System.out.println("  POST http://localhost:" + PORT + "/api/login");
        System.out.println("  GET  http://localhost:" + PORT + "/api/productos");
        System.out.println("  POST http://localhost:" + PORT + "/api/pedidos");
        System.out.println("====================================================");
    }

    private static void agregarCors(HttpExchange exchange) {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
    }

    private static String leerCuerpo(HttpExchange exchange) throws IOException {
        try (InputStream is = exchange.getRequestBody()) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static void enviarJson(HttpExchange exchange, int statusCode, Object data) throws IOException {
        String json = gson.toJson(data);
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

   private static String htmlInterfazPOS() {
        return """
<!DOCTYPE html>
<html lang="es">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>Burger Paradise — POS Mostrador</title>
<style>
  :root {
    --bg: #efe8d8;
    --paper: #f7f2e7;
    --ink: #171514;
    --muted: #5c534b;
    --pink: #eb7c92;
    --green: #1d5c46;
    --gold: #f4a918;
    --coral: #df5d28;
    --ok: #15803d;
    --err: #b91c1c;
  }
  * { box-sizing: border-box; }
  body {
    margin: 0;
    font-family: 'Segoe UI', system-ui, -apple-system, sans-serif;
    background-color: var(--bg);
    color: var(--ink);
    min-height: 100vh;
  }
  header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    flex-wrap: wrap;
    gap: 14px;
    padding: 14px 26px;
    background: var(--paper);
    border-bottom: 3px solid var(--ink);
    position: sticky;
    top: 0;
    z-index: 10;
  }
  .brand {
    display: flex;
    align-items: center;
    gap: 14px;
  }
  .seal {
    width: 54px;
    height: 54px;
    border-radius: 50%;
    border: 2.5px solid var(--ink);
    background: var(--bg);
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    font-weight: 900;
    line-height: 1;
    box-shadow: 2px 2px 0 var(--ink);
  }
  .seal .monogram {
    font-size: 1.15rem;
    letter-spacing: -1px;
  }
  .seal .sub {
    font-size: 0.45rem;
    letter-spacing: 0.6px;
    margin-top: 2px;
    text-transform: uppercase;
  }
  .brand h1 {
    margin: 0;
    font-size: 1.4rem;
    font-weight: 900;
    letter-spacing: 0.5px;
    text-transform: uppercase;
  }
  .brand small {
    color: var(--muted);
    font-size: 0.84rem;
    font-weight: 600;
  }
  .cajero-tag {
    background: var(--pink);
    color: var(--ink);
    border: 2px solid var(--ink);
    padding: 7px 14px;
    border-radius: 999px;
    font-size: 0.84rem;
    font-weight: 700;
    box-shadow: 2px 2px 0 var(--ink);
  }
  .layout {
    display: grid;
    grid-template-columns: 1fr 375px;
    gap: 22px;
    padding: 22px 26px;
    max-width: 1380px;
    margin: 0 auto;
  }
  @media (max-width: 960px) {
    .layout { grid-template-columns: 1fr; }
  }
  .controls-bar {
    display: flex;
    flex-wrap: wrap;
    gap: 10px;
    margin-bottom: 16px;
    align-items: center;
  }
  .search-input {
    flex: 1;
    min-width: 210px;
    background: var(--paper);
    border: 2px solid var(--ink);
    color: var(--ink);
    padding: 10px 14px;
    border-radius: 10px;
    font-size: 0.94rem;
    font-weight: 600;
    outline: none;
    box-shadow: 2px 2px 0 var(--ink);
  }
  .cat-tabs {
    display: flex;
    gap: 8px;
    flex-wrap: wrap;
  }
  .cat-btn {
    background: var(--paper);
    color: var(--ink);
    border: 2px solid var(--ink);
    padding: 8px 13px;
    border-radius: 999px;
    font-weight: 800;
    font-size: 0.82rem;
    cursor: pointer;
    box-shadow: 2px 2px 0 var(--ink);
  }
  .cat-btn.active {
    background: var(--green);
    color: #fff;
  }
  .menu-grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(225px, 1fr));
    gap: 14px;
  }
  .item-card {
    background: var(--paper);
    border: 2px solid var(--ink);
    border-radius: 14px;
    padding: 15px;
    display: flex;
    flex-direction: column;
    justify-content: space-between;
    gap: 12px;
    box-shadow: 3px 3px 0 var(--ink);
    transition: transform 0.12s ease;
  }
  .item-card:hover { transform: translate(-1px, -1px); }
  .item-top {
    display: flex;
    justify-content: space-between;
    align-items: flex-start;
    gap: 8px;
  }
  .item-name {
    font-weight: 800;
    font-size: 1rem;
    line-height: 1.25;
  }
  .stock-pill {
    font-size: 0.74rem;
    font-weight: 800;
    padding: 3px 8px;
    border-radius: 999px;
    border: 1.5px solid var(--ink);
    background: #dcfce7;
    color: var(--ok);
    white-space: nowrap;
  }
  .stock-pill.low {
    background: #fee2e2;
    color: var(--err);
  }
  .item-price {
    font-size: 1.15rem;
    font-weight: 900;
    color: var(--coral);
    margin-top: 8px;
  }
  .btn-add {
    width: 100%;
    background: var(--gold);
    color: var(--ink);
    border: 2px solid var(--ink);
    padding: 9px 12px;
    border-radius: 9px;
    font-weight: 900;
    cursor: pointer;
    box-shadow: 2px 2px 0 var(--ink);
  }
  .btn-add:hover { background: #fbb932; }
  .btn-add:disabled { opacity: 0.45; cursor: not-allowed; }
  .ticket {
    background: var(--paper);
    border: 2.5px solid var(--ink);
    border-radius: 16px;
    padding: 20px;
    position: sticky;
    top: 90px;
    box-shadow: 4px 4px 0 var(--ink);
  }
  .ticket-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 12px;
  }
  .ticket-header h2 {
    margin: 0;
    font-size: 1.12rem;
    font-weight: 900;
    background: var(--pink);
    border: 2px solid var(--ink);
    padding: 4px 12px;
    border-radius: 999px;
  }
  .mode-group {
    display: flex;
    gap: 6px;
    background: var(--bg);
    padding: 4px;
    border-radius: 10px;
    border: 2px solid var(--ink);
    margin-bottom: 14px;
  }
  .mode-btn {
    flex: 1;
    background: transparent;
    color: var(--ink);
    border: none;
    padding: 7px 8px;
    border-radius: 7px;
    font-weight: 800;
    font-size: 0.78rem;
    cursor: pointer;
  }
  .mode-btn.active {
    background: var(--ink);
    color: var(--paper);
  }
  .ticket-items {
    max-height: 290px;
    overflow-y: auto;
    margin: 10px 0;
  }
  .ticket-row {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 9px 0;
    border-bottom: 1.5px dashed var(--ink);
    gap: 8px;
  }
  .qty-box { display: flex; align-items: center; gap: 6px; }
  .qty-btn {
    width: 28px;
    height: 28px;
    border-radius: 7px;
    border: 2px solid var(--ink);
    background: var(--bg);
    color: var(--ink);
    font-weight: 900;
    cursor: pointer;
  }
  .total-line {
    display: flex;
    justify-content: space-between;
    margin-top: 14px;
    padding-top: 12px;
    border-top: 2.5px solid var(--ink);
    font-size: 1.22rem;
    font-weight: 900;
  }
  .total-line span:last-child { color: var(--coral); }
  .btn-checkout {
    width: 100%;
    margin-top: 14px;
    padding: 13px;
    border: 2px solid var(--ink);
    border-radius: 10px;
    background: var(--green);
    color: #fff;
    font-weight: 900;
    font-size: 0.98rem;
    cursor: pointer;
    box-shadow: 3px 3px 0 var(--ink);
  }
  .btn-checkout:hover { filter: brightness(1.06); }
  .status-box {
    margin-top: 12px;
    padding: 11px 12px;
    border-radius: 10px;
    background: var(--bg);
    border: 2px solid var(--ink);
    font-size: 0.86rem;
    font-weight: 700;
  }
  .status-box.ok { background: #dcfce7; color: var(--ok); }
  .status-box.err { background: #fee2e2; color: var(--err); }
</style>
</head>
<body>
  <header>
    <div class="brand">
      <div class="seal">
        <span class="monogram">BP</span>
        <span class="sub">PARADISE CO</span>
      </div>
      <div>
        <h1>Burger Paradise</h1>
        <small>Buenas Burgers • Punto de Venta en Mostrador</small>
      </div>
    </div>
    <div class="cajero-tag">Caja: admin@burgerparadise.local (#2)</div>
  </header>

  <main class="layout">
    <section>
      <div class="controls-bar">
        <input id="buscador" class="search-input" type="text" placeholder="Buscar en la carta (Bendita, Burgara, Papas, Limón)..." oninput="renderCatalogo()">
        <div class="cat-tabs">
          <button class="cat-btn active" onclick="setCategoria('TODOS', this)">Todos</button>
          <button class="cat-btn" onclick="setCategoria('BURGERS', this)">Burgers</button>
          <button class="cat-btn" onclick="setCategoria('PAPAS', this)">Papas y Mix</button>
          <button class="cat-btn" onclick="setCategoria('BEBIDAS', this)">Bebidas y Cervezas</button>
        </div>
      </div>
      <div id="productos" class="menu-grid">Cargando carta...</div>
    </section>

    <aside class="ticket">
      <div class="ticket-header">
        <h2>Orden de Caja</h2>
        <small id="modo-etiqueta" style="font-weight:800; color:var(--muted);">MOSTRADOR</small>
      </div>

      <div class="mode-group">
        <button class="mode-btn active" onclick="setModo('MOSTRADOR', this)">Mostrador</button>
        <button class="mode-btn" onclick="setModo('MESA', this)">En Mesa</button>
        <button class="mode-btn" onclick="setModo('LLEVAR', this)">Para Llevar</button>
      </div>

      <div id="carrito" class="ticket-items">
        <div style="color: var(--muted); font-size: 0.9rem; font-weight:600;">Selecciona productos de la carta para iniciar la venta.</div>
      </div>

      <div class="total-line">
        <span>Total</span>
        <span id="total">$0</span>
      </div>

      <button class="btn-checkout" onclick="confirmarPedido()">Cobrar y Registrar Venta</button>
      <div id="estado" class="status-box">Listo para registrar ventas en caja.</div>
    </aside>
  </main>

<script>
const API = 'http://localhost:8080/api';
let catalogo = [];
let carrito = [];
let modoVenta = 'MOSTRADOR';
let categoriaActiva = 'TODOS';

function formatoCOP(v) {
  return '$' + Number(v).toLocaleString('es-CO');
}

function detectarCategoria(nombre) {
  const n = nombre.toLowerCase();
  if (n.includes('burger') || n.includes('paradise 24') || n.includes('burgara') || n.includes('39°') || n.includes('angus') || n.includes('philly') || n.includes('crispy') || n.includes('tenders') || n.includes('doble') || n.includes('triple') || n.includes('combo') || n.includes('netflix') || n.includes('compartimos') || n.includes('picar')) {
    return 'BURGERS';
  }
  if (n.includes('papas') || n.includes('fries') || n.includes('mix') || n.includes('sunset')) {
    return 'PAPAS';
  }
  return 'BEBIDAS';
}

function setCategoria(cat, btn) {
  categoriaActiva = cat;
  document.querySelectorAll('.cat-btn').forEach(b => b.classList.remove('active'));
  btn.classList.add('active');
  renderCatalogo();
}

function setModo(modo, btn) {
  modoVenta = modo;
  document.getElementById('modo-etiqueta').innerText = modo;
  document.querySelectorAll('.mode-btn').forEach(b => b.classList.remove('active'));
  btn.classList.add('active');
}

async function cargarProductos() {
  const res = await fetch(API + '/productos');
  catalogo = await res.json();
  renderCatalogo();
}

function renderCatalogo() {
  const q = (document.getElementById('buscador').value || '').toLowerCase().trim();
  const filtrados = catalogo.filter(p => {
    const matchTexto = p.nombre.toLowerCase().includes(q);
    const matchCat = categoriaActiva === 'TODOS' || detectarCategoria(p.nombre) === categoriaActiva;
    return matchTexto && matchCat;
  });
  const cont = document.getElementById('productos');
  cont.innerHTML = '';

  if (filtrados.length === 0) {
    cont.innerHTML = '<div style="color:var(--muted); font-weight:700;">No hay productos en este filtro.</div>';
    return;
  }

  filtrados.forEach(p => {
    const agotado = p.stockActual <= 0;
    const pocoStock = p.stockActual > 0 && p.stockActual <= 5;
    const card = document.createElement('div');
    card.className = 'item-card';
    card.innerHTML = `
      <div>
        <div class="item-top">
          <div class="item-name">${p.nombre}</div>
          <span class="stock-pill ${agotado || pocoStock ? 'low' : ''}">Stock: ${p.stockActual}</span>
        </div>
        <div class="item-price">${formatoCOP(p.precioUnit)}</div>
      </div>
      <button class="btn-add" ${agotado ? 'disabled' : ''} onclick="agregar(${p.idProducto})">
        ${agotado ? 'Agotado' : '+ Agregar'}
      </button>
    `;
    cont.appendChild(card);
  });
}

function agregar(idProducto) {
  const prod = catalogo.find(x => x.idProducto === idProducto);
  if (!prod) return;
  const existente = carrito.find(x => x.idProducto === idProducto);
  if (existente) {
    if (existente.cantidad < prod.stockActual) existente.cantidad += 1;
  } else {
    carrito.push({ idProducto: prod.idProducto, nombre: prod.nombre, precio: prod.precioUnit, cantidad: 1 });
  }
  renderCarrito();
}

function cambiarCantidad(idProducto, delta) {
  const idx = carrito.findIndex(x => x.idProducto === idProducto);
  if (idx === -1) return;
  const prod = catalogo.find(x => x.idProducto === idProducto);
  const nueva = carrito[idx].cantidad + delta;
  if (nueva <= 0) {
    carrito.splice(idx, 1);
  } else if (!prod || nueva <= prod.stockActual) {
    carrito[idx].cantidad = nueva;
  }
  renderCarrito();
}

function renderCarrito() {
  const cont = document.getElementById('carrito');
  if (carrito.length === 0) {
    cont.innerHTML = '<div style="color: var(--muted); font-size: 0.9rem; font-weight:600;">Selecciona productos de la carta para iniciar la venta.</div>';
    document.getElementById('total').innerText = '$0';
    return;
  }
  let total = 0;
  cont.innerHTML = carrito.map(item => {
    const sub = item.cantidad * item.precio;
    total += sub;
    return `
      <div class="ticket-row">
        <div>
          <div style="font-weight:800;">${item.nombre}</div>
          <small style="color:var(--muted); font-weight:600;">${formatoCOP(item.precio)} • Sub: ${formatoCOP(sub)}</small>
        </div>
        <div class="qty-box">
          <button class="qty-btn" onclick="cambiarCantidad(${item.idProducto}, -1)">-</button>
          <strong>${item.cantidad}</strong>
          <button class="qty-btn" onclick="cambiarCantidad(${item.idProducto}, 1)">+</button>
        </div>
      </div>
    `;
  }).join('');
  document.getElementById('total').innerText = formatoCOP(total);
}

async function confirmarPedido() {
  const estado = document.getElementById('estado');
  if (carrito.length === 0) {
    estado.className = 'status-box err';
    estado.innerText = 'Agrega al menos un producto a la orden.';
    return;
  }
  const payload = {
    idCliente: null,
    idUsuario: 2,
    items: carrito.map(i => ({ idProducto: i.idProducto, cantidad: i.cantidad }))
  };
  const res = await fetch(API + '/pedidos', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload)
  });
  const data = await res.json();
  if (res.ok) {
    estado.className = 'status-box ok';
    estado.innerText = 'Venta #' + data.idPedido + ' (' + modoVenta + ') registrada e inventario descontado.';
    carrito = [];
    renderCarrito();
    cargarProductos();
  } else {
    estado.className = 'status-box err';
    estado.innerText = 'Error: ' + (data.error || 'No se pudo registrar la venta');
  }
}

cargarProductos();
</script>
</body>
</html>
""";
    }
