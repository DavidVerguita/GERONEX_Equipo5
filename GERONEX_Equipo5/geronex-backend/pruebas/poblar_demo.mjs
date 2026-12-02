// GERONEX - Llena la operación con datos de demostración realistas (usa la API, no toca la base directo).
// Crea clientes y agentes ficticios y ~30 viajes en todas las etapas: por cotizar, cotizados,
// por validar, confirmados, rechazados y cancelados. Así las bandejas no se ven vacías.
//
// Uso:  $env:GERONEX_API="http://20.69.91.86/api"; node poblar_demo.mjs
// Requiere las cuentas de demo admin, agente1 y reserva1 (contraseña Demo12345).
// Si ya se corrió (existe la cliente "mariana.lopez" con viajes), no hace nada.
const API = process.env.GERONEX_API || 'http://localhost:8080/api';
const CLAVE = 'Demo12345';

async function pedir(metodo, ruta, cuerpo, token) {
    const h = { 'Content-Type': 'application/json' };
    if (token) h.Authorization = 'Bearer ' + token;
    const r = await fetch(API + ruta, { method: metodo, headers: h, body: cuerpo ? JSON.stringify(cuerpo) : undefined });
    const datos = await r.json().catch(() => null);
    if (!r.ok) throw new Error(`${metodo} ${ruta} -> ${r.status} ${datos?.mensaje || ''} ${JSON.stringify(datos?.errores || {})}`);
    return datos;
}
const entrar = async u => (await pedir('POST', '/auth/login', { nombreUsuario: u, contrasena: CLAVE })).token;
const dia = n => { const f = new Date(); f.setDate(f.getDate() + n); return f.toISOString().slice(0, 10); };

// [usuario (máx. 15), nombre]
const CLIENTES = [
    ['mariana.lopez', 'Mariana López Ruiz'], ['jorge.ramirez', 'Jorge Ramírez Soto'], ['ana.torres', 'Ana Sofía Torres'],
    ['luis.hdz', 'Luis Hernández Vega'], ['fernanda.c', 'Fernanda Castillo'], ['diego.mtz', 'Diego Martínez Peña'],
    ['valeria.g', 'Valeria Gómez Ibarra'], ['ricardo.salas', 'Ricardo Salas'], ['paola.mendoza', 'Paola Mendoza Ríos'],
    ['emilio.reyes', 'Emilio Reyes Cano'], ['camila.ortiz', 'Camila Ortiz'], ['andres.flores', 'Andrés Flores Luna']];
const AGENTES = [['agente2', 'Roberto Aguilar', '5523344556'], ['agente3', 'Daniela Navarro', '5534455667']];

// [destino, días hasta el viaje, noches, personas, presupuesto, necesidades, etapa]
// etapa: NUEVA, COTIZADA, POR_VALIDAR, CONFIRMADA, RECHAZADA (por el responsable), CANCELADA (por el cliente)
const VIAJES = [
    ['París', 40, 6, 2, 120000, 'Luna de miel, hotel céntrico y paseo por el Sena', 'NUEVA'],
    ['Tokio', 60, 8, 2, 160000, 'Queremos ver el Monte Fuji', 'NUEVA'],
    ['Cancún', 15, 4, 4, 60000, 'Familia con dos niños, todo incluido', 'NUEVA'],
    ['Nueva York', 25, 5, 3, 95000, 'Viaje de amigas, musical en Broadway', 'NUEVA'],
    ['Cusco', 45, 5, 2, 70000, 'Machu Picchu sin prisas', 'NUEVA'],
    ['Barcelona', 70, 7, 2, null, 'Aniversario, nos gusta la comida', 'NUEVA'],
    ['Oaxaca', 12, 3, 2, 18000, 'Gastronomía y mezcal', 'NUEVA'],
    ['Dubái', 80, 5, 2, 140000, 'Safari en el desierto', 'NUEVA'],
    ['Roma', 35, 6, 4, 150000, 'Viaje familiar, Vaticano y Coliseo', 'COTIZADA'],
    ['Los Cabos', 20, 4, 2, 50000, 'Avistamiento de ballenas', 'COTIZADA'],
    ['Bali', 90, 9, 2, 130000, 'Templos y arrozales', 'COTIZADA'],
    ['Madrid', 50, 5, 1, 60000, 'Viaje de trabajo con un día libre', 'COTIZADA'],
    ['Puerto Vallarta', 18, 4, 5, 55000, 'Grupo de amigos, Islas Marietas', 'COTIZADA'],
    ['Londres', 55, 6, 2, 110000, null, 'POR_VALIDAR'],
    ['Río de Janeiro', 65, 7, 2, 90000, 'Cristo Redentor y playas', 'POR_VALIDAR'],
    ['CDMX', 10, 3, 3, 20000, 'Museos y Xochimilco', 'POR_VALIDAR'],
    ['Santorini', 75, 5, 2, 120000, 'Atardecer en Oia', 'POR_VALIDAR'],
    ['Las Vegas', 30, 4, 4, 80000, 'Gran Cañón en helicóptero', 'POR_VALIDAR'],
    ['Tulum', 22, 4, 2, 35000, 'Cenotes', 'CONFIRMADA'],
    ['Ámsterdam', 48, 5, 2, 95000, 'Canales y molinos', 'CONFIRMADA'],
    ['Buenos Aires', 58, 6, 2, 85000, 'Tango y vino', 'CONFIRMADA'],
    ['Mérida', 16, 4, 6, 45000, 'Familia grande, cenotes y Uxmal', 'CONFIRMADA'],
    ['El Cairo', 85, 6, 2, 120000, 'Pirámides y crucero por el Nilo', 'CONFIRMADA'],
    ['Sídney', 100, 10, 2, 200000, 'Primera vez en Australia', 'CONFIRMADA'],
    ['San Miguel de Allende', 14, 3, 2, 22000, 'Fin de semana romántico', 'CONFIRMADA'],
    ['Venecia', 52, 4, 2, 90000, 'Paseo en góndola', 'RECHAZADA'],
    ['Punta Cana', 28, 5, 4, 70000, 'Todo incluido', 'RECHAZADA'],
    ['Guadalajara', 26, 3, 2, 15000, 'Tequila', 'CANCELADA'],
    ['Lisboa', 62, 5, 2, 80000, null, 'CANCELADA'],
    ['Estambul', 72, 6, 2, 100000, 'Bazar y Bósforo', 'CONFIRMADA']];

const MOTIVOS = ['El hotel no tiene habitaciones para esas fechas', 'El proveedor no confirmó la disponibilidad'];

console.log('Poblando datos de demostración en ' + API);
const tAdmin = await entrar('admin');

// Clientes (si ya existen, solo se inicia sesión)
const tokens = {};
for (const [u, nombre] of CLIENTES) {
    try {
        await pedir('POST', '/auth/registro', { nombreUsuario: u, correo: u + '@correo.example', contrasena: CLAVE, confirmarContrasena: CLAVE, nombre });
    } catch (e) { if (!String(e.message).includes('409')) throw e; }
    tokens[u] = await entrar(u);
    // El registro pone el nombre de usuario como nombre: se cambia por el nombre completo
    try { await pedir('PUT', '/usuarios/me', { nombre, correo: u + '@correo.example' }, tokens[u]); } catch { /* opcional */ }
}
const yaHay = await pedir('GET', '/solicitudes/mias', null, tokens['mariana.lopez']);
if (yaHay.length) { console.log('Ya se habían cargado los datos de demostración: no se repite.'); process.exit(0); }

// Agentes extra
for (const [u, nombre, telefono] of AGENTES) {
    try { await pedir('POST', '/admin/usuarios', { nombreUsuario: u, correo: u + '@geronex.mx', contrasena: CLAVE, rol: 'AGENTE', nombre, telefono }, tAdmin); }
    catch (e) { if (!String(e.message).includes('409')) throw e; }
}
const tAgentes = [await entrar('agente1'), await entrar('agente2'), await entrar('agente3')];
const tReserva = await entrar('reserva1');
const catalogo = await pedir('GET', '/servicios');

let n = 0;
for (const [i, [destino, dias, noches, personas, presupuesto, necesidades, etapa]] of VIAJES.entries()) {
    const cliente = CLIENTES[i % CLIENTES.length][0];
    const tc = tokens[cliente];
    const sol = await pedir('POST', '/solicitudes', {
        destino, fechaInicio: dia(dias), fechaFin: dia(dias + noches), numPersonas: personas, presupuesto, necesidades
    }, tc);
    n++;
    if (etapa === 'NUEVA') continue;

    // El agente arma una cotización: un hotel, un vuelo si hay, y un tour o traslado
    const del = catalogo.filter(s => s.destino === destino && s.cupoDisponible > 0);
    const elegir = cat => del.filter(s => s.categoria === cat)[i % Math.max(1, del.filter(s => s.categoria === cat).length)];
    const piezas = [elegir('HOTEL'), elegir('VUELO'), elegir(i % 2 ? 'PAQUETE' : 'TRANSPORTE')].filter(Boolean);
    const cantidad = s => s.unidad.includes('noche') ? Math.min(noches, s.cupoDisponible)
        : s.unidad.includes('persona') ? Math.min(personas, s.cupoDisponible) : 1;
    const notas = ['Te armé la opción con mejor ubicación.', 'Incluye traslados; el precio puede variar según temporada.', 'Opción equilibrada para tu presupuesto.'][i % 3];
    const cot = await pedir('POST', '/cotizaciones', {
        idSolicitud: sol.idSolicitud, notas, detalles: piezas.map(s => ({ idServicio: s.idServicio, cantidad: cantidad(s) }))
    }, tAgentes[i % 3]);
    if (etapa === 'COTIZADA') continue;

    const res = await pedir('POST', `/cotizaciones/${cot.idCotizacion}/aceptar`, null, tc);
    if (etapa === 'POR_VALIDAR') continue;
    if (etapa === 'RECHAZADA') {
        await pedir('POST', `/reservaciones/${res.idReservacion}/rechazar`, { motivo: MOTIVOS[i % 2] }, tReserva);
        continue;
    }
    if (etapa === 'CANCELADA' && i % 2) { // una se cancela por validar (sin cargo) y otra ya confirmada (5%)
        await pedir('POST', `/reservaciones/${res.idReservacion}/cancelar`, null, tc);
        continue;
    }
    await pedir('POST', `/reservaciones/${res.idReservacion}/confirmar`, null, tReserva);
    if (etapa === 'CANCELADA') await pedir('POST', `/reservaciones/${res.idReservacion}/cancelar`, null, tc);
}
console.log(`Listo: ${CLIENTES.length} clientes, ${AGENTES.length} agentes nuevos y ${n} viajes en todas las etapas.`);
