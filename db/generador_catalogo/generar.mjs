// Genera: db/07_catalogo_mundial.sql, img/destinos/<slug>.svg (web), res/drawable/dest_<slug>.xml (Android)
// Uso (desde Geronex2): node db/generador_catalogo/generar.mjs .
// Para agregar destinos se edita destinos.mjs y se vuelve a correr (los ids son fijos: se puede repetir).
import { writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { DESTINOS } from './destinos.mjs';
import { azar, figuras, svg, vector } from './ilustraciones.mjs';

const raiz = process.argv[2];
const slug = t => t.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '');
const q = t => "'" + String(t).replace(/'/g, "''") + "'";

// ------------------------------------------------------------ proveedores ficticios (ids 101+)
const PROV = [
  ['Grupo Hotelero Sol y Mar', '9982223344', 'reservas@solymar.example'],
  ['Hoteles Boutique del Mundo', '5523456789', 'ventas@boutiquemundo.example'],
  ['Cadena Hotelera Horizonte', '5534567890', 'contacto@horizonte.example'],
  ['Hostales Mochila Feliz', '3312345678', 'hola@mochilafeliz.example'],
  ['Aerolíneas Globo Azul', '5545678901', 'ventas@globoazul.example'],
  ['TransAtlántica Air', '5556789012', 'reservas@transatlantica.example'],
  ['Pacífico Airways', '3323456789', 'ventas@pacificoair.example'],
  ['Vuelos Águila Real', '8112345678', 'contacto@aguilareal.example'],
  ['Traslados Express GX', '5567890123', 'operacion@trasladosexpress.example'],
  ['EuroRiel Pases', '5578901234', 'pases@euroriel.example'],
  ['AutoRenta Mundial', '5589012345', 'rentas@autorentamundial.example'],
  ['Mundo Tours', '5590123456', 'tours@mundotours.example'],
  ['Rutas de Asia y Oceanía', '5501234567', 'asia@rutasasia.example'],
  ['Andes y Selva Aventura', '9612345678', 'aventura@andesyselva.example'],
  ['Desiertos y Safaris', '5511122233', 'safari@desiertos.example'],
  ['Cruceros y Lanchas del Caribe', '9983334455', 'mar@crucaribe.example'],
];
const ID = Object.fromEntries(PROV.map((p, i) => [p[0], 101 + i]));

// ------------------------------------------------------------ precios por region (MXN)
const REGION = {
  MX: { hotel: 1, vuelo: [1900, 4200], aerolinea: 'Vuelos Águila Real', origenes: ['CDMX', 'Monterrey', 'Guadalajara'] },
  NA: { hotel: 2.1, vuelo: [6500, 11500], aerolinea: 'Aerolíneas Globo Azul', origenes: ['CDMX', 'Guadalajara', 'Monterrey'] },
  CA: { hotel: 1.4, vuelo: [6800, 11000], aerolinea: 'Aerolíneas Globo Azul', origenes: ['CDMX', 'Cancún'] },
  SA: { hotel: 1.3, vuelo: [12500, 21000], aerolinea: 'Pacífico Airways', origenes: ['CDMX', 'Cancún'] },
  EU: { hotel: 2.4, vuelo: [19500, 29000], aerolinea: 'TransAtlántica Air', origenes: ['CDMX', 'Cancún'] },
  AS: { hotel: 1.7, vuelo: [26000, 39000], aerolinea: 'Pacífico Airways', origenes: ['CDMX', 'Tijuana'] },
  ME: { hotel: 1.9, vuelo: [24000, 36000], aerolinea: 'TransAtlántica Air', origenes: ['CDMX'] },
  OC: { hotel: 2.2, vuelo: [31000, 45000], aerolinea: 'Pacífico Airways', origenes: ['CDMX', 'Tijuana'] },
};
const TOUR_PROV = { MX: 'Mundo Tours', NA: 'Mundo Tours', CA: 'Cruceros y Lanchas del Caribe', SA: 'Andes y Selva Aventura', EU: 'Mundo Tours', AS: 'Rutas de Asia y Oceanía', ME: 'Desiertos y Safaris', OC: 'Rutas de Asia y Oceanía' };

const HOTELES = [
  // [plantilla, nivel (multiplica el precio base), proveedor, descripcion]
  [d => `Gran Hotel ${d}`, 2.3, 'Cadena Hotelera Horizonte', 'Habitación de lujo con desayuno buffet, spa y alberca'],
  [d => `${d} Boutique Suites`, 1.6, 'Hoteles Boutique del Mundo', 'Suite de diseño en zona céntrica, desayuno incluido'],
  [d => `Hotel Plaza ${d}`, 1.15, 'Cadena Hotelera Horizonte', 'Habitación doble estándar cerca de los principales atractivos'],
  [d => `Hostal Mochila Feliz ${d}`, 0.42, 'Hostales Mochila Feliz', 'Habitación privada sencilla con baño compartido y cocina común'],
];
const HOTEL_PLAYA = [d => `Resort Sol y Mar ${d} Todo Incluido`, 2.6, 'Grupo Hotelero Sol y Mar', 'Habitación frente al mar con alimentos, bebidas y actividades'];

const servicios = [], cupos = [];
let id = 1001;
function agregar(cat, prov, nombre, desc, destino, precio, unidad, rnd) {
  const total = [4, 8, 10, 12, 15, 20, 25, 30, 40, 50][Math.floor(rnd() * 10)];
  // Unos pocos casi agotados o agotados para que el catalogo se vea real
  const r = rnd();
  const disp = r < 0.04 ? 0 : r < 0.12 ? Math.max(1, Math.floor(total * 0.15)) : total - Math.floor(rnd() * total * 0.3);
  servicios.push(`(${id}, ${cat}, ${ID[prov]}, ${q(nombre.slice(0, 100))}, ${q(desc)}, ${q(destino)}, ${precio.toFixed(2)}, ${q(unidad)})`);
  cupos.push(`(${id}, ${total}, ${disp})`);
  id++;
}
const redondear = v => Math.round(v / 10) * 10;

const imagenes = [];
for (const [destino, pais, region, paisaje, monumento, tours] of DESTINOS) {
  const rnd = azar('cat-' + destino);
  const reg = REGION[region];
  const base = (900 + rnd() * 700) * reg.hotel;
  const playa = paisaje === 'playa' || ['Cancún', 'Los Cabos'].includes(destino);
  const hoteles = playa ? [HOTEL_PLAYA, HOTELES[1], HOTELES[2], HOTELES[3]] : HOTELES;
  for (const [nombre, nivel, prov, desc] of hoteles) agregar(1, prov, nombre(destino), desc + '.', destino, redondear(base * nivel), 'por noche', rnd);
  // Vuelos desde Mexico (no se agrega vuelo si el origen es el mismo destino)
  const origenes = reg.origenes.filter(o => o !== destino).slice(0, region === 'MX' ? 2 : 2);
  origenes.forEach((o, i) => {
    const p = reg.vuelo[0] + rnd() * (reg.vuelo[1] - reg.vuelo[0]) + i * 900;
    agregar(2, i === 0 ? reg.aerolinea : 'Vuelos Águila Real', `Vuelo ${o} - ${destino}`,
      `Viaje redondo en clase turista${region === 'MX' ? ', maleta de 25 kg' : ', 2 maletas de 23 kg y comidas a bordo'}.`, destino, redondear(p), 'por persona', rnd);
  });
  if (region !== 'MX' && region !== 'NA' && region !== 'CA') {
    agregar(2, 'TransAtlántica Air', `Vuelo CDMX - ${destino} en clase ejecutiva`, 'Viaje redondo con asiento cama, salón VIP y equipaje prioritario.', destino,
      redondear((reg.vuelo[1] + rnd() * 6000) * 2.6), 'por persona', rnd);
  }
  // Transporte
  agregar(3, 'Traslados Express GX', 'Traslado aeropuerto - hotel', 'Camioneta privada hasta 6 personas, ida y vuelta.', destino, redondear((600 + rnd() * 500) * reg.hotel), 'por viaje', rnd);
  if (region === 'EU') agregar(3, 'EuroRiel Pases', `Pase de transporte ${destino} 3 días`, 'Metro, autobús y tranvía ilimitados durante 72 horas.', destino, redondear(700 + rnd() * 500), 'por persona', rnd);
  else agregar(3, 'AutoRenta Mundial', `Renta de auto en ${destino} (5 días)`, 'Auto compacto con seguro amplio y kilometraje libre.', destino, redondear((3200 + rnd() * 1800) * Math.min(reg.hotel, 1.8)), 'por viaje', rnd);
  // Tours y paquetes
  tours.forEach((t, i) => agregar(4, TOUR_PROV[region], t, i === 0 ? 'Día completo con guía en español, transporte y entradas.' : 'Medio día con guía, transporte y bebida incluida.',
    destino, redondear((i === 0 ? 1400 : 950) * reg.hotel + rnd() * 600), 'por persona', rnd));
  agregar(4, TOUR_PROV[region], `Paquete ${destino} 5 días / 4 noches`, `Vuelo redondo desde CDMX, hotel 4 estrellas con desayuno, traslados y el tour "${tours[0]}".`, destino,
    redondear(reg.vuelo[0] * 1.15 + base * 1.3 * 4 + 1500 * reg.hotel), 'por persona', rnd);

  if (paisaje) imagenes.push([slug(destino), paisaje, monumento, `${destino}, ${pais}`]);
}

const sql = `-- =====================================================================
-- GERONEX - Catalogo mundial (${DESTINOS.length} destinos, ${servicios.length} servicios, ${PROV.length} proveedores)
-- REQUISITO: 03_esquema_negocio.sql y 04_datos_ejemplo.sql.
-- Seguro de volver a ejecutar: ids fijos (proveedores 101+, servicios 1001+) con INSERT IGNORE.
-- Los proveedores, precios (MXN) y cupos son FICTICIOS. Lo genero un script a partir de
-- una lista de destinos; despues el responsable de proveedores agrega mas desde la web o la app.
-- =====================================================================

USE geronex;

INSERT IGNORE INTO proveedor (id_proveedor, nombre, telefono, correo) VALUES
${PROV.map((p, i) => `    (${101 + i}, ${q(p[0])}, ${q(p[1])}, ${q(p[2])})`).join(',\n')};

INSERT IGNORE INTO servicio
    (id_servicio, id_categoria, id_proveedor, nombre, descripcion, destino, precio, unidad) VALUES
${servicios.map(x => '    ' + x).join(',\n')};

INSERT IGNORE INTO disponibilidad (id_servicio, cupo_total, cupo_disponible) VALUES
${cupos.map(x => '    ' + x).join(',\n')};

-- Comprobacion: servicios por tipo
SELECT c.nombre AS categoria, COUNT(*) AS servicios
FROM servicio s JOIN categoria_servicio c ON c.id_categoria = s.id_categoria
GROUP BY c.nombre;
`;
writeFileSync(join(raiz, 'db', '07_catalogo_mundial.sql'), sql);

for (const [sl, paisaje, monumento, etiqueta] of imagenes) {
  const figs = figuras(sl, paisaje, monumento);
  writeFileSync(join(raiz, 'GERONEX_Equipo5', 'img', 'destinos', sl + '.svg'), svg(figs, etiqueta));
  writeFileSync(join(raiz, 'GeronexAndroid', 'app', 'src', 'main', 'res', 'drawable', 'dest_' + sl.replace(/-/g, '_') + '.xml'), vector(figs, etiqueta));
}
console.log(JSON.stringify(imagenes.map(i => i[0])));
console.log(`${servicios.length} servicios, ${imagenes.length} ilustraciones`);
