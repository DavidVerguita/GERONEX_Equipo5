// GERONEX - Prueba automática del módulo del responsable de proveedores.
// Uso:  node prueba_proveedores.mjs            (backend local)
//       $env:GERONEX_API="http://20.69.91.86/api"; node prueba_proveedores.mjs   (Azure)
// Requiere las cuentas de demo proveedor1 y cliente1 (las crea instalar_en_vm.sh).
const API = process.env.GERONEX_API || 'http://localhost:8080/api';
let pasaron = 0; const fallaron = [];
function ok(cond, nombre, detalle = '') {
    if (cond) { pasaron++; console.log('  ✔ ' + nombre); } else { fallaron.push(nombre); console.log('  ✖ ' + nombre + '  → ' + detalle); }
}
async function pedir(metodo, ruta, cuerpo, token, tipo = 'application/json') {
    const h = { 'Content-Type': tipo };
    if (token) h.Authorization = 'Bearer ' + token;
    const r = await fetch(API + ruta, { method: metodo, headers: h, body: cuerpo === undefined ? undefined : (tipo === 'application/json' ? JSON.stringify(cuerpo) : cuerpo) });
    const texto = await r.text();
    let datos = null; try { datos = JSON.parse(texto); } catch { datos = texto; }
    return { estado: r.status, datos, tipo: r.headers.get('content-type') };
}
const entrar = async (u) => (await pedir('POST', '/auth/login', { nombreUsuario: u, contrasena: 'Demo12345' })).datos.token;
const resumen = r => r.estado + ' ' + JSON.stringify(r.datos).slice(0, 160);

// PNG de 1x1 pixel
const PNG = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==', 'base64');
const marca = Date.now().toString().slice(-6);

console.log('Módulo de proveedores contra ' + API);
const tProv = await entrar('proveedor1');
const tCli = await entrar('cliente1');
ok(!!tProv, 'proveedor1 inicia sesión');

let r = await pedir('GET', '/gestion/servicios', undefined, tProv);
ok(r.estado === 200 && r.datos.length > 100, 'Lista todos los servicios (catálogo mundial cargado)', resumen(r));
r = await pedir('GET', '/gestion/servicios', undefined, tCli);
ok(r.estado === 403, 'Un cliente no entra al módulo (403)', resumen(r));
r = await pedir('GET', '/gestion/servicios');
ok(r.estado === 401, 'Sin sesión no entra (401)', resumen(r));

r = await pedir('POST', '/gestion/proveedores', { nombre: 'Prueba Hoteles ' + marca, telefono: '5512345678', correo: 'p' + marca + '@prueba.example' }, tProv);
ok(r.estado === 201 && r.datos.estatus === 'ACTIVO', 'Alta de proveedor', resumen(r));
const idProv = r.datos.idProveedor;
r = await pedir('POST', '/gestion/proveedores', { nombre: 'prueba hoteles ' + marca }, tProv);
ok(r.estado === 409, 'No permite dos proveedores con el mismo nombre (409)', resumen(r));
r = await pedir('POST', '/gestion/proveedores', { nombre: 'X', telefono: '123' }, tProv);
ok(r.estado === 400 && r.datos.errores.telefono, 'Valida el teléfono de 10 dígitos', resumen(r));

const servicio = { idCategoria: 1, idProveedor: idProv, nombre: 'Hotel de prueba ' + marca, destino: 'Reikiavik', descripcion: 'Prueba', precio: 1999.5, unidad: 'por noche', cupoTotal: 10 };
r = await pedir('POST', '/gestion/servicios', servicio, tProv);
ok(r.estado === 201 && r.datos.cupoDisponible === 10 && r.datos.imagen === null, 'Alta de servicio con cupo 10', resumen(r));
const idServ = r.datos.idServicio;
r = await pedir('GET', '/servicios/' + idServ);
ok(r.estado === 200 && r.datos.destino === 'Reikiavik', 'El servicio nuevo aparece en el catálogo público', resumen(r));
r = await pedir('POST', '/gestion/servicios', { ...servicio, precio: -5, unidad: 'por hora' }, tProv);
ok(r.estado === 400 && r.datos.errores.precio && r.datos.errores.unidad, 'Valida precio negativo y unidad inválida', resumen(r));

r = await pedir('PUT', '/gestion/servicios/' + idServ, { ...servicio, precio: 2500, cupoTotal: 25 }, tProv);
ok(r.estado === 200 && r.datos.cupoTotal === 25 && r.datos.cupoDisponible === 25 && Number(r.datos.precio) === 2500, 'Cambio de precio y cupo', resumen(r));

r = await pedir('PUT', `/gestion/servicios/${idServ}/imagen`, PNG, tProv, 'image/png');
ok(r.estado === 200 && String(r.datos.imagen).startsWith(`/servicios/${idServ}/imagen?v=`), 'Sube la foto del servicio', resumen(r));
const ruta = r.datos.imagen;
const foto = await fetch(API + ruta);
ok(foto.status === 200 && foto.headers.get('content-type') === 'image/png', 'La foto se descarga sin sesión con su tipo correcto', foto.status + ' ' + foto.headers.get('content-type'));
r = await pedir('PUT', `/gestion/servicios/${idServ}/imagen`, '<html><script>alert(1)</script></html>', tProv, 'image/png');
ok(r.estado === 400, 'Rechaza un archivo que no es imagen aunque diga image/png', resumen(r));
r = await pedir('GET', '/servicios/' + idServ);
ok(r.datos.imagen === ruta, 'El catálogo público trae la ruta de la foto', resumen(r));

r = await pedir('PATCH', `/gestion/servicios/${idServ}/estatus`, { estatus: 'INACTIVO' }, tProv);
ok(r.estado === 200 && r.datos.estatus === 'INACTIVO', 'Baja lógica del servicio', resumen(r));
r = await pedir('GET', '/servicios/' + idServ);
ok(r.estado === 404, 'Un servicio inactivo ya no está en el catálogo', resumen(r));

r = await pedir('PATCH', `/gestion/proveedores/${idProv}/estatus`, { estatus: 'INACTIVO' }, tProv);
ok(r.estado === 200 && r.datos.servicios === 1, 'Baja lógica del proveedor (cuenta sus servicios)', resumen(r));
r = await pedir('POST', '/gestion/servicios', servicio, tProv);
ok(r.estado === 400, 'No deja dar de alta servicios con un proveedor inactivo', resumen(r));

console.log(`\nResultado: ${pasaron} de ${pasaron + fallaron.length} pasaron.`);
if (fallaron.length) { console.log('Fallaron:\n - ' + fallaron.join('\n - ')); process.exit(1); }
