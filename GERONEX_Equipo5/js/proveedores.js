// Lógica de proveedores.html: módulo del responsable de proveedores (las utilidades compartidas están en geronex.js)
if (requerirRol('RESPONSABLE_PROVEEDORES', 'ADMINISTRADOR')) {
    pintarNav();
    const $ = id => document.getElementById(id);
    const UNIDAD_SUGERIDA = { HOTEL: 'por noche', VUELO: 'por persona', TRANSPORTE: 'por viaje', PAQUETE: 'por persona' };
    let servicios = [], proveedores = [], categorias = [];
    let categoria = '', mostrar = 30;
    let editando = null;     // servicio que se está editando (null = alta)
    let fotoNueva = null;    // Blob JPEG ya reducido, listo para subir

    // ------------------------------------------------------------ carga
    async function cargar() {
        try {
            [servicios, proveedores, categorias] = await Promise.all([
                api('/gestion/servicios'), api('/gestion/proveedores'), api('/categorias', { publica: true })]);
            ocultarMensaje('msg');
            pintarTodo();
        } catch (e) { manejarError(e, 'msg'); }
    }

    function pintarTodo() {
        const activos = servicios.filter(s => s.estatus === 'ACTIVO');
        $('resumen').innerHTML = htmlResumen([
            { valor: activos.length, texto: 'Servicios activos', tono: 'verde' },
            { valor: new Set(activos.map(s => s.destino)).size, texto: 'Destinos', tono: 'azul' },
            { valor: proveedores.filter(p => p.estatus === 'ACTIVO').length, texto: 'Proveedores activos', tono: 'naranja' },
            { valor: activos.filter(s => s.cupoDisponible <= 5).length, texto: 'Con cupo bajo o agotado', tono: 'rojo' }
        ]);
        $('n-servicios').textContent = servicios.length;
        $('n-proveedores').textContent = proveedores.length;
        $('chips').innerHTML = '<button class="chip" data-cat="">Todos</button>' + categorias.map(c =>
            `<button class="chip" data-cat="${esc(c.nombre)}">${esc(NOMBRE_CATEGORIA[c.nombre] || c.nombre)}</button>`).join('');
        llenarSelect($('f-destino'), [...new Set(servicios.map(s => s.destino))].sort((a, b) => a.localeCompare(b, 'es')), 'Todos los destinos');
        llenarSelect($('f-proveedor'), proveedores.map(p => p.nombre), 'Todos los proveedores');
        $('destinos').innerHTML = [...new Set(servicios.map(s => s.destino))].map(d => `<option value="${esc(d)}">`).join('');
        pintarServicios();
        pintarProveedores();
    }

    function llenarSelect(sel, valores, todos) {
        const actual = sel.value;
        sel.innerHTML = `<option value="">${todos}</option>` + valores.map(v => `<option value="${esc(v)}">${esc(v)}</option>`).join('');
        sel.value = valores.includes(actual) ? actual : '';
    }

    // ------------------------------------------------------------ servicios
    function pintarServicios(masResultados) {
        if (masResultados !== true) mostrar = 30;
        document.querySelectorAll('#chips .chip').forEach(c => c.classList.toggle('activo', c.dataset.cat === categoria));
        const texto = normalizar($('f-texto').value);
        const lista = servicios.filter(s => (!categoria || s.categoria === categoria)
            && (!$('f-destino').value || s.destino === $('f-destino').value)
            && (!$('f-proveedor').value || s.proveedor === $('f-proveedor').value)
            && (!$('f-estatus').value || s.estatus === $('f-estatus').value)
            && (!$('f-pocos').checked || s.cupoDisponible <= 5)
            && (!$('f-sin-foto').checked || !s.imagen)
            && (!texto || normalizar(`${s.nombre} ${s.destino} ${s.proveedor}`).includes(texto)));
        $('contador').textContent = `${lista.length} de ${servicios.length} servicios`;
        if (!lista.length) { $('lista-servicios').innerHTML = '<div class="vacio">No hay servicios con esos filtros.</div>'; return; }
        $('lista-servicios').innerHTML = lista.slice(0, mostrar).map(htmlServicio).join('')
            + (lista.length > mostrar ? `<div class="acciones" style="justify-content:center"><button class="btn btn-azul" data-ver-mas>Ver más (${lista.length - mostrar} restantes)</button></div>` : '');
    }

    function htmlServicio(s) {
        const pct = s.cupoTotal ? Math.round(100 * s.cupoDisponible / s.cupoTotal) : 0;
        const tono = s.cupoDisponible === 0 ? 'cero' : s.cupoDisponible <= 5 ? 'bajo' : '';
        return `<article class="panel ${s.estatus === 'INACTIVO' ? 'inactivo' : ''}">
            <div class="fila-servicio">
                <img src="${imagenServicio(s)}" alt="" loading="lazy">
                <div>
                    <div class="fila-titulo"><h3>${esc(s.nombre)}</h3>${badge(s.estatus)}</div>
                    <div class="meta">${esc(NOMBRE_CATEGORIA[s.categoria] || s.categoria)} · <strong>${esc(s.destino)}</strong> · ${esc(s.proveedor)}${s.imagen ? ' · con foto propia' : ''}</div>
                    <div class="meta">${esc(s.descripcion || 'Sin descripción')}</div>
                </div>
                <div class="lado">
                    <div class="precio">${dinero(s.precio)} <small>${esc(s.unidad)}</small></div>
                    <div class="meta">${s.cupoDisponible} de ${s.cupoTotal} lugares libres</div>
                    <div class="cupo-barra" style="margin-left:auto"><span class="${tono}" style="width:${pct}%"></span></div>
                    <div class="acciones">
                        <button class="btn btn-claro btn-chico" data-editar="${s.idServicio}">Editar</button>
                        ${s.estatus === 'ACTIVO'
                            ? `<button class="btn btn-peligro btn-chico" data-estatus="${s.idServicio}" data-valor="INACTIVO">Desactivar</button>`
                            : `<button class="btn btn-verde btn-chico" data-estatus="${s.idServicio}" data-valor="ACTIVO">Activar</button>`}
                    </div>
                </div>
            </div>
        </article>`;
    }

    $('chips').addEventListener('click', ev => {
        const c = ev.target.closest('.chip');
        if (c) { categoria = c.dataset.cat; pintarServicios(); }
    });
    for (const id of ['f-texto']) $(id).addEventListener('input', pintarServicios);
    for (const id of ['f-destino', 'f-proveedor', 'f-estatus', 'f-pocos', 'f-sin-foto']) $(id).addEventListener('change', pintarServicios);

    $('lista-servicios').addEventListener('click', async ev => {
        if (ev.target.closest('[data-ver-mas]')) { mostrar += 30; return pintarServicios(true); }
        const editar = ev.target.closest('[data-editar]');
        if (editar) return abrirServicio(servicios.find(s => s.idServicio === Number(editar.dataset.editar)));
        const cambiar = ev.target.closest('[data-estatus]');
        if (!cambiar) return;
        const baja = cambiar.dataset.valor === 'INACTIVO';
        if (baja && !(await preguntar('¿Desactivar este servicio?', 'Ya no aparecerá en el catálogo ni se podrá cotizar. Las cotizaciones y reservaciones que ya lo tienen no cambian.', { aceptar: 'Desactivar', peligro: true }))) return;
        cambiar.disabled = true;
        try {
            const s = await enviar(`/gestion/servicios/${cambiar.dataset.estatus}/estatus`, 'PATCH', { estatus: cambiar.dataset.valor });
            toast(`"${s.nombre}" ahora está ${baja ? 'inactivo' : 'activo'}.`);
            cargar();
        } catch (e) { manejarError(e, 'msg'); cambiar.disabled = false; }
    });

    // ------------------------------------------------------------ alta y cambio de servicio
    function abrirServicio(s) {
        editando = s || null;
        fotoNueva = null;
        $('s-archivo').value = '';
        ocultarMensaje('msg-servicio');
        $('titulo-servicio').textContent = s ? 'Editar servicio' : 'Nuevo servicio';
        $('s-categoria').innerHTML = categorias.map(c => `<option value="${c.idCategoria}">${esc(NOMBRE_CATEGORIA[c.nombre] || c.nombre)}</option>`).join('');
        // Solo proveedores activos (y el actual, aunque esté inactivo, para no perderlo al editar)
        $('s-proveedor').innerHTML = proveedores.filter(p => p.estatus === 'ACTIVO' || (s && p.idProveedor === s.idProveedor))
            .map(p => `<option value="${p.idProveedor}">${esc(p.nombre)}${p.estatus === 'ACTIVO' ? '' : ' (inactivo)'}</option>`).join('');
        $('s-categoria').value = s ? s.idCategoria : categorias[0]?.idCategoria;
        $('s-proveedor').value = s ? s.idProveedor : $('s-proveedor').options[0]?.value;
        $('s-nombre').value = s ? s.nombre : '';
        $('s-destino').value = s ? s.destino : '';
        $('s-descripcion').value = s ? s.descripcion || '' : '';
        $('s-precio').value = s ? s.precio : '';
        $('s-unidad').value = s ? s.unidad : UNIDAD_SUGERIDA[categorias[0]?.nombre] || 'por persona';
        $('s-cupo').value = s ? s.cupoTotal : 10;
        $('s-cupo-nota').textContent = s ? `Reservados: ${s.cupoTotal - s.cupoDisponible}. Si cambias el cupo total, los lugares libres se ajustan sin perder lo reservado.` : '';
        $('s-foto').src = s ? imagenServicio(s) : 'img/destinos/generico.svg';
        $('s-foto-nota').textContent = s && s.imagen ? 'Tiene foto propia. Elige otra para reemplazarla.' : 'Sin foto propia: se usa la ilustración del destino.';
        $('dlg-servicio').showModal();
        $('s-nombre').focus();
    }

    // Al cambiar el tipo se sugiere cómo se cobra (se puede cambiar)
    $('s-categoria').addEventListener('change', () => {
        const c = categorias.find(x => x.idCategoria === Number($('s-categoria').value));
        if (c && UNIDAD_SUGERIDA[c.nombre]) $('s-unidad').value = UNIDAD_SUGERIDA[c.nombre];
    });
    // Si todavía no hay foto propia, la vista previa sigue al destino que se escribe
    $('s-destino').addEventListener('input', () => {
        if (!fotoNueva && !(editando && editando.imagen)) $('s-foto').src = imagenDestino($('s-destino').value);
    });

    $('s-archivo').addEventListener('change', async () => {
        const archivo = $('s-archivo').files[0];
        if (!archivo) return;
        try {
            fotoNueva = await reducirImagen(archivo);
            $('s-foto').src = URL.createObjectURL(fotoNueva);
            $('s-foto-nota').textContent = `Foto lista (${Math.round(fotoNueva.size / 1024)} KB). Se sube al guardar.`;
        } catch {
            fotoNueva = null;
            mostrarMensaje('msg-servicio', 'No se pudo leer ese archivo. Usa una imagen JPG, PNG o WEBP.', 'error');
        }
    });

    // Reduce la foto a 1280 px como máximo y la convierte a JPEG (pesa mucho menos que la original del celular)
    function reducirImagen(archivo) {
        return new Promise((resolver, rechazar) => {
            const img = new Image();
            img.onload = () => {
                const escala = Math.min(1, 1280 / Math.max(img.width, img.height));
                const lienzo = document.createElement('canvas');
                lienzo.width = Math.round(img.width * escala);
                lienzo.height = Math.round(img.height * escala);
                const ctx = lienzo.getContext('2d');
                ctx.fillStyle = '#fff'; // las PNG transparentes quedarían negras en JPEG
                ctx.fillRect(0, 0, lienzo.width, lienzo.height);
                ctx.drawImage(img, 0, 0, lienzo.width, lienzo.height);
                URL.revokeObjectURL(img.src);
                lienzo.toBlob(b => b ? resolver(b) : rechazar(), 'image/jpeg', 0.85);
            };
            img.onerror = rechazar;
            img.src = URL.createObjectURL(archivo);
        });
    }

    $('form-servicio').addEventListener('submit', async ev => {
        ev.preventDefault();
        if (!ev.target.reportValidity()) return;
        const boton = botonDe(ev); boton.disabled = true;
        try {
            const datos = {
                idCategoria: Number($('s-categoria').value), idProveedor: Number($('s-proveedor').value),
                nombre: $('s-nombre').value.trim(), destino: $('s-destino').value.trim(),
                descripcion: $('s-descripcion').value.trim(), precio: Number($('s-precio').value),
                unidad: $('s-unidad').value, cupoTotal: Number($('s-cupo').value)
            };
            let s = editando ? await enviar('/gestion/servicios/' + editando.idServicio, 'PUT', datos)
                : await enviar('/gestion/servicios', 'POST', datos);
            if (fotoNueva) s = await api(`/gestion/servicios/${s.idServicio}/imagen`, { method: 'PUT', body: fotoNueva });
            $('dlg-servicio').close();
            toast(editando ? `Se guardaron los cambios de "${s.nombre}".` : `"${s.nombre}" ya está en el catálogo de ${s.destino}.`);
            cargar();
        } catch (e) { manejarError(e, 'msg-servicio'); }
        finally { boton.disabled = false; }
    });

    // ------------------------------------------------------------ proveedores
    function pintarProveedores() {
        const texto = normalizar($('f-prov-texto').value);
        const lista = proveedores.filter(p => !texto || normalizar(`${p.nombre} ${p.correo || ''}`).includes(texto));
        $('contador-prov').textContent = `${lista.length} de ${proveedores.length} proveedores`;
        $('lista-proveedores').innerHTML = lista.length ? `<div class="tabla-wrap"><table class="tabla">
            <thead><tr><th>Proveedor</th><th>Contacto</th><th class="num">Servicios</th><th>Estatus</th><th></th></tr></thead>
            <tbody>${lista.map(p => `<tr>
                <td><strong>${esc(p.nombre)}</strong></td>
                <td>${esc(p.correo || 'Sin correo')}<div class="meta">${esc(p.telefono || 'Sin teléfono')}</div></td>
                <td class="num">${p.servicios}</td>
                <td>${badge(p.estatus)}</td>
                <td class="num" style="white-space:nowrap">
                    <button class="btn btn-claro btn-chico" data-ver-prov="${esc(p.nombre)}">Ver servicios</button>
                    <button class="btn btn-claro btn-chico" data-editar-prov="${p.idProveedor}">Editar</button>
                    ${p.estatus === 'ACTIVO'
                        ? `<button class="btn btn-peligro btn-chico" data-estatus-prov="${p.idProveedor}" data-valor="INACTIVO">Desactivar</button>`
                        : `<button class="btn btn-verde btn-chico" data-estatus-prov="${p.idProveedor}" data-valor="ACTIVO">Activar</button>`}
                </td></tr>`).join('')}</tbody></table></div>` : '<p class="meta">Ningún proveedor coincide.</p>';
    }
    $('f-prov-texto').addEventListener('input', pintarProveedores);

    $('lista-proveedores').addEventListener('click', async ev => {
        const ver = ev.target.closest('[data-ver-prov]');
        if (ver) { $('f-proveedor').value = ver.dataset.verProv; return cambiarVista('servicios'); }
        const editar = ev.target.closest('[data-editar-prov]');
        if (editar) return abrirProveedor(proveedores.find(p => p.idProveedor === Number(editar.dataset.editarProv)));
        const cambiar = ev.target.closest('[data-estatus-prov]');
        if (!cambiar) return;
        const baja = cambiar.dataset.valor === 'INACTIVO';
        if (baja && !(await preguntar('¿Desactivar este proveedor?', 'Ya no se podrá elegir para servicios nuevos. Sus servicios actuales siguen como están.', { aceptar: 'Desactivar', peligro: true }))) return;
        cambiar.disabled = true;
        try {
            const p = await enviar(`/gestion/proveedores/${cambiar.dataset.estatusProv}/estatus`, 'PATCH', { estatus: cambiar.dataset.valor });
            toast(`${p.nombre} ahora está ${baja ? 'inactivo' : 'activo'}.`);
            cargar();
        } catch (e) { manejarError(e, 'msg'); cambiar.disabled = false; }
    });

    let proveedorEditando = null;
    function abrirProveedor(p) {
        proveedorEditando = p || null;
        ocultarMensaje('msg-proveedor');
        $('titulo-proveedor').textContent = p ? 'Editar proveedor' : 'Nuevo proveedor';
        $('p-nombre').value = p ? p.nombre : '';
        $('p-telefono').value = p ? p.telefono || '' : '';
        $('p-correo').value = p ? p.correo || '' : '';
        $('dlg-proveedor').showModal();
        $('p-nombre').focus();
    }

    $('form-proveedor').addEventListener('submit', async ev => {
        ev.preventDefault();
        if (!ev.target.reportValidity()) return;
        const boton = botonDe(ev); boton.disabled = true;
        try {
            const datos = { nombre: $('p-nombre').value.trim(), telefono: $('p-telefono').value.trim(), correo: $('p-correo').value.trim() };
            const p = proveedorEditando ? await enviar('/gestion/proveedores/' + proveedorEditando.idProveedor, 'PUT', datos)
                : await enviar('/gestion/proveedores', 'POST', datos);
            $('dlg-proveedor').close();
            toast(proveedorEditando ? `Se guardaron los datos de ${p.nombre}.` : `${p.nombre} se dio de alta. Ya puedes agregarle servicios.`);
            cargar();
        } catch (e) { manejarError(e, 'msg-proveedor'); }
        finally { boton.disabled = false; }
    });

    // ------------------------------------------------------------ pestañas y botones
    function cambiarVista(vista) {
        document.querySelectorAll('#pestanas button').forEach(b => b.classList.toggle('activo', b.dataset.vista === vista));
        $('vista-servicios').hidden = vista !== 'servicios';
        $('vista-proveedores').hidden = vista !== 'proveedores';
        if (vista === 'servicios') pintarServicios();
    }
    $('pestanas').addEventListener('click', ev => {
        const b = ev.target.closest('[data-vista]');
        if (b) cambiarVista(b.dataset.vista);
    });
    $('btn-nuevo-servicio').addEventListener('click', () => abrirServicio(null));
    $('btn-nuevo-proveedor').addEventListener('click', () => abrirProveedor(null));
    for (const d of document.querySelectorAll('dialog')) {
        d.addEventListener('click', ev => { if (ev.target.closest('[data-cerrar]')) d.close(); });
    }

    cargar();
}
