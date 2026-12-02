# Guía para la presentación final (2 de diciembre de 2026)

Duración total: unos **25 minutos**, en 4 bloques. Cada bloque se reparte entre los 3:
**Omar** (base de datos), **David** (backend, web y Azure) y **Yael** (Android).

> Regla de oro: no se alcanza a mostrar todo. Muestra **un flujo completo que funcione**
> y menciona lo demás de palabra ("también se puede filtrar, buscar, ordenar…").

---

## 1. Reparto del tiempo

| Bloque | Min | Omar | David | Yael |
|---|---|---|---|---|
| 1. Problemática, equipo y proyecto | 5 | La agencia iamonos y su problema (todo manual, sin control de cupo) | Qué es GERONEX y la solución (web + app + una sola API y una sola base) | El equipo, roles del sistema (7) y alcance |
| 2. PowerPoint | 5 | Base de datos: diagrama E-R, tablas y reglas | Arquitectura: Spring Boot, JWT, Azure (nginx y Tomcat) | App Android: pantallas y cómo habla con la API |
| 3. Web (sin código) | 10 | Catálogo público y responsable de proveedores | Cliente → agente → reservaciones (flujo completo) | Administrador y comprobante/cancelación |
| 4. Android | 5 | Invitado y catálogo con fotos | Cliente pide un viaje y acepta | Un rol de empleado (agente o proveedores) en el celular |

### Bloque 3: web, 10 minutos (en este orden; si se acaba el tiempo, se corta al final)

Abrir **http://20.69.91.86** (la VM de Azure). Cada persona usa su propia pestaña (Ctrl+T y pegar la
dirección): cada pestaña guarda su propia sesión.

1. **Omar, 3 min: catálogo y proveedores**
   - Sin sesión: la portada muestra **79 destinos y más de 900 servicios**; filtrar por *Vuelos*, buscar "París", "Ver detalle".
   - Entrar como `proveedor1` → **Proveedores y servicios**: resumen arriba, filtros, cupo de cada servicio.
   - **Nuevo servicio**: tipo Hotel, destino "Reikiavik", precio, cupo y **foto desde la computadora** → Guardar.
   - Volver a la portada: el hotel ya aparece con su foto.
2. **David, 4 min: el flujo del negocio**
   - `cliente1` → *Mis viajes* → nueva solicitud a París.
   - `agente1` → la solicitud aparece sola (se actualiza cada 10 s) → arma la cotización (cantidades sugeridas, total contra presupuesto).
   - `cliente1` acepta → recibe su **folio GX-…**.
   - `reserva1` ve el cupo de cada servicio → **confirma** (se descuenta el cupo).
3. **Yael, 3 min: administración y cierre**
   - `admin` → resumen de la operación, crear una cuenta de agente, desactivar una cuenta.
   - `cliente1` → comprobante (imprimible) → **cancelar**: aplica el cargo del 5%.

Si sobra tiempo: rechazar una reservación con motivo (la solicitud regresa al agente) o intentar abrir
`admin.html` con el cliente (lo regresa a su página).

### Bloque 4: Android, 5 minutos

1. Abrir la app **sin iniciar sesión** (modo invitado): destinos populares y catálogo con fotos.
2. Tocar "Pedir un viaje" → la app pide iniciar sesión → entrar como `cliente1` → pedir un viaje → *Mis viajes*.
3. Cerrar sesión y entrar como `agente1` (o `proveedor1`): **la app muestra su espacio de trabajo**,
   igual que la web (bandeja de solicitudes y cotizador, o proveedores y servicios con foto de la galería).
4. Decir de palabra: "los 7 roles funcionan en Android, igual que en la web; es la misma API y la misma base".

### Cuentas de demo (contraseña `Demo12345`)

| Usuario | Rol |
|---|---|
| `admin` | Administrador |
| `agente1`, `agente2`, `agente3` | Agente |
| `reserva1` | Responsable de reservaciones |
| `proveedor1` | Responsable de proveedores (nuevo) |
| `auditor1` | Auditor |
| `supervisor1` | Supervisor (tiene otra contraseña: la que le pusieron al crearlo) |
| `cliente1`, `mariana.lopez`, `jorge.ramirez`… | Clientes (los segundos ya tienen viajes en todas las etapas) |

---

## 2. Emulador de Android Studio con Azure

**Sí funciona, y es más fácil que con el teléfono.** El emulador sale a internet por la computadora,
así que llega a la VM de Azure sin cable USB ni `adb reverse`.

**Hacerlo HOY con internet** (descarga varios GB). Requisitos de la PC: 8 GB de RAM o más, unos 15 GB
libres y la virtualización activada en el BIOS (si el emulador dice "HAXM/WHPX/Hypervisor", es eso).

1. Instalar la versión **más nueva** de Android Studio (el proyecto usa AGP 9.3 y compileSdk 37).
2. *File → Open* → elegir la carpeta **`GeronexAndroid`** (no la raíz del repositorio).
   Esperar a que termine *Gradle sync* (barra de abajo). Si pide instalar "Android SDK Platform 37"
   o "Build Tools", aceptar.
3. **Device Manager** (ícono de teléfono a la derecha) → **+ → Create Virtual Device** → *Pixel 8* →
   imagen del sistema **API 36 o 37, x86_64** (botón de descarga) → Finish → ▶ para encenderlo.
4. **Build → Select Build Variant…** → en `app` elegir **azure** (apunta a `http://20.69.91.86/api`).
5. Arriba, elegir el emulador en la lista de dispositivos y ▶ **Run 'app'**. La app abre como invitado.
6. Si se presenta con la VM de Tomcat: en la app, **Entrar** → abajo *Servidor: …* → escribir
   `http://<IP de su VM>/api` → Guardar. Desde ahí la app usa esa VM (se queda guardado).

Para que se vea grande en el proyector: en la ventana del emulador, botón de "pantalla completa" o
*View → Tool Windows → Running Devices* y arrastrarla a una ventana aparte.
4. Si la IP de la VM cambió (ver punto 4), **no hay que recompilar**: en la pantalla de inicio de sesión,
   abajo dice *Servidor: …*; se toca y se escribe la nueva, por ejemplo `http://20.69.91.86/api`.

Otras direcciones útiles para ese mismo botón:

| Dónde está el backend | Dirección en la app |
|---|---|
| VM de Azure con nginx (David) | `http://20.69.91.86/api` |
| VM de Azure con Tomcat (compañero) | `http://<IP de su VM>/api` |
| IntelliJ en la misma PC que el emulador | `http://10.0.2.2:8080/api` |
| Teléfono por USB con `adb reverse tcp:8080 tcp:8080` | `http://localhost:8080/api` |

Atajo sin abrir el proyecto: arrastrar el archivo `app-azure.apk` encima de la ventana del emulador lo instala.
Está en `GeronexAndroid\app\build\outputs\apk\azure\app-azure.apk` (después de compilar).

---

## 3. Presentar en la PC de tu amigo

Como el backend y la base viven en Azure, **la PC solo necesita un navegador y Android Studio**.
No hace falta IntelliJ ni MySQL en esa PC.

1. **Encender la VM** (David): portal de Azure → Máquinas virtuales → la VM → *Iniciar*.
   Esperar 2 minutos y abrir `http://20.69.91.86/api/salud` (debe decir `"estado":"OK"`).
   Todo arranca solo: MySQL, el backend y nginx.
2. **Código de Android en la PC del amigo** (una sola vez, hoy):
   ```powershell
   git clone -b FrontendWebYBackend https://github.com/DavidVerguita/GERONEX_Equipo5.git
   ```
   Abrir en Android Studio **solo la carpeta `GeronexAndroid`** (no la raíz). La primera vez descarga Gradle y
   el SDK 37: hacerlo **hoy con internet**, no en la presentación. Después: variante **azure** y Run (punto 2).
   - Si su Android Studio es viejo y no abre el proyecto (pide AGP 9.3 / compileSdk 37), la salida rápida es
     instalar el APK ya compilado: pásale `app-azure.apk` por USB o Drive y arrástralo al emulador.
3. **Web**: en su navegador, `http://20.69.91.86`. Nada que instalar.

> **Cuidado con la IP.** Si la VM se *detiene (desasignada)* desde el portal y su IP pública es **dinámica**,
> al encenderla puede tener **otra IP**. Revísala en el portal (Información general → Dirección IP pública).
> Si cambió: la web se abre con la nueva IP y en la app se cambia con el botón *Servidor*.
> Para evitarlo: en el portal, la IP pública → Configuración → Asignación **Estática** (cuesta unos centavos al día).

---

## 4. Dos VMs: la de David con nginx y la del compañero con Tomcat

Ya quedó preparado: el mismo código sale como **JAR** (nginx) o como **WAR** (Tomcat 11, con la web adentro).

| | VM de David | VM del compañero |
|---|---|---|
| Servidor web | nginx (puerto 80) reenvía `/api` al JAR | Tomcat 11 (puerto 80) con el WAR como ROOT |
| Backend | `geronex-backend.jar` como servicio `geronex` | `ROOT.war` dentro de Tomcat (servicio `tomcat`) |
| Base de datos | MySQL en la misma VM | MySQL en su propia VM (otra base, otros datos) |
| Web | `http://20.69.91.86` | `http://<su IP>` |
| App | Servidor `http://20.69.91.86/api` | Servidor `http://<su IP>/api` |

**¿Puede subir todo a su Azure?** Sí. Necesita:
- Una VM **Ubuntu 22.04 o 24.04** (1 GB de RAM alcanza; el script crea 2 GB de swap).
- En *Redes* de su VM, puertos **22 (SSH)** y **80 (HTTP)** abiertos.
- Su llave `.pem`, la IP y el usuario de su VM.

**Cómo se sube** (desde la laptop de David, que ya tiene Maven y Java; tarda unos 10 minutos la primera vez):
```powershell
cd "D:\A S U S\batiz2\GERONEX\geronexes de claude\Geronex2"
powershell -ExecutionPolicy Bypass -File azure\subir_a_azure.ps1 -Servidor tomcat -Ip <SU_IP> -Usuario <su_usuario> -Llave "<ruta a su llave .pem>"
```
Pide una contraseña para MySQL (Enter = una al azar). Al final dice `LISTO`. El script:
instala Java 21 y MySQL, crea la base con todo el catálogo, descarga **Tomcat 11 de Apache** (verifica su
firma), lo deja en el puerto 80, despliega el WAR y crea las cuentas de demo.

Comprobar (las pruebas automáticas contra su VM):
```powershell
cd GERONEX_Equipo5\geronex-backend\pruebas
$env:GERONEX_API="http://<SU_IP>/api"; node prueba_api.mjs
```
Para llenar su VM con viajes de ejemplo: `$env:GERONEX_API="http://<SU_IP>/api"; node poblar_demo.mjs`

### Si tu compañero lo sube con su propio Claude Code

Él clona el repositorio en su PC y le pega esto a su Claude Code (cambiando los datos en `< >`):

```text
Clona https://github.com/DavidVerguita/GERONEX_Equipo5.git en la rama FrontendWebYBackend.
Lee CLAUDE.md y la sección 4 de GUIA_PRESENTACION.md. Quiero desplegar GERONEX en MI
máquina virtual de Azure usando Tomcat (modo tomcat), con el script azure\subir_a_azure.ps1:
  -Servidor tomcat -Ip <IP de mi VM> -Usuario <mi usuario de la VM> -Llave "<ruta de mi llave .pem>"
Mi VM es Ubuntu <22.04/24.04> y ya tiene abiertos los puertos 22 y 80.
Si falta Maven, instálalo con winget (Apache.Maven); Java 21+ puede ser el de Android Studio.
Cuando la contraseña de MySQL se pida, déjame escribirla a mí.
No tengo Node.js: NO corras los archivos .mjs de pruebas ni instales Node.
Para comprobar que quedó bien usa curl.exe (viene con Windows):
  curl.exe http://<IP de mi VM>/api/salud            -> debe decir "estado":"OK"
  curl.exe http://<IP de mi VM>/api/categorias       -> debe listar HOTEL, VUELO, TRANSPORTE y PAQUETE
  curl.exe -I http://<IP de mi VM>/                  -> debe responder 200 (la página web)
Dime qué salió. No modifiques el código del proyecto sin preguntarme.
```

Qué necesita tener él: Git, PowerShell (viene con Windows), su llave `.pem` y Java 21+ (el de Android
Studio sirve). Maven lo puede instalar su Claude. **No necesita Node.js.**

Después, para que su VM tenga viajes de ejemplo como la de David, **David** lo corre desde su laptop
(que sí tiene Node): `$env:GERONEX_API="http://<IP de su VM>/api"; node poblar_demo.mjs` en la carpeta `pruebas`.

Qué decir en la presentación: "Desplegamos el mismo sistema de dos formas: con **nginx como proxy inverso**
delante del JAR de Spring Boot (Tomcat embebido), y como **WAR en un Tomcat 11 independiente**. Las dos
VMs tienen su propia base de datos; la app elige a cuál conectarse desde el botón *Servidor*."

---

## 5. Qué se agregó hoy

- **Responsable de proveedores** (web `proveedores.html` y Android): alta y cambio de proveedores y
  servicios de cualquier tipo, precio, cupo total (sin perder lo ya reservado), baja lógica y **foto propia**
  (se reduce a 1280 px y se guarda en la base, tabla `imagen_servicio`).
- **Catálogo mundial**: 79 destinos en América, Europa, Asia, África y Oceanía; 908 servicios nuevos,
  16 proveedores ficticios y una ilustración por destino (web y Android).
- **Operación con vida**: 12 clientes y 30 viajes en todas las etapas (`pruebas/poblar_demo.mjs`).
- **Android**: modo invitado, los 7 roles con su espacio de trabajo y dirección del servidor editable.
- **Azure**: hora de México en la VM (antes, de 6 PM a medianoche "mañana" ya contaba como "hoy").
- Pruebas contra Azure: `prueba_api.mjs` 92/92, `prueba_agente.mjs` 24/24, `prueba_proveedores.mjs` 19/19.
