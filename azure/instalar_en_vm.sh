#!/usr/bin/env bash
# =====================================================================
# GERONEX - Instala o actualiza todo dentro de la VM Ubuntu de Azure.
#
# Lo sube y lo ejecuta subir_a_azure.ps1 (desde la laptop). A mano sería:
#     bash ~/geronex_subida/instalar_en_vm.sh 20.69.91.86           (nginx + JAR)
#     bash ~/geronex_subida/instalar_en_vm.sh 20.12.34.56 tomcat    (Tomcat 11 + WAR)
#
# Qué deja funcionando:
#   - MySQL con la base "geronex" (scripts 01, 03, 04, 06 y 07) y el usuario geronex_app
#   - Modo nginx (VM de David): el backend (JAR) como servicio "geronex" en 127.0.0.1:8080
#     y nginx en el puerto 80 sirviendo la web y reenviando /api/ al backend
#   - Modo tomcat (VM del compañero): Tomcat 11 en el puerto 80 con el WAR como ROOT;
#     el WAR trae la web adentro, así que web y API salen del mismo Tomcat
#   - Cuentas de demo (solo la primera vez): admin, agente1, reserva1, proveedor1, cliente1
# Se puede correr varias veces: la segunda vez solo actualiza el JAR y la web.
# =====================================================================
set -euo pipefail

IP_PUBLICA="${1:-}"
MODO="${2:-nginx}"                        # nginx o tomcat
case "$MODO" in nginx|tomcat) ;; *) echo "ERROR: el segundo parámetro debe ser nginx o tomcat"; exit 1 ;; esac
DIR="$(cd "$(dirname "$0")" && pwd)"     # carpeta con lo que subió subir_a_azure.ps1
ENV_FILE=/etc/geronex/geronex.env         # secretos: solo root los puede leer
WEB=/var/www/geronex

paso() { echo; echo "== $*"; }

# ---------------------------------------------------------------------
paso "1/7 Memoria de intercambio (las VM pequeñas de Azure tienen 1 GB de RAM)"
if [ "$(free -m | awk '/Mem:/ {print $2}')" -lt 2000 ] && ! swapon --show | grep -q /swapfile; then
    sudo fallocate -l 2G /swapfile
    sudo chmod 600 /swapfile
    sudo mkswap /swapfile >/dev/null
    sudo swapon /swapfile
    grep -q /swapfile /etc/fstab || echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab >/dev/null
    echo "Swap de 2 GB creada."
else
    echo "No hace falta."
fi

# La agencia trabaja en hora de México: sin esto la VM (UTC) cree que "mañana" ya es "hoy" desde las 6 PM
if [ "$(timedatectl show -p Timezone --value 2>/dev/null)" != "America/Mexico_City" ]; then
    sudo timedatectl set-timezone America/Mexico_City
    sudo systemctl restart mysql 2>/dev/null || true
    echo "Zona horaria: America/Mexico_City"
fi

# ---------------------------------------------------------------------
paso "2/7 Paquetes: Java 21, MySQL y $MODO"
JAVA21=/usr/lib/jvm/java-21-openjdk-amd64/bin/java
FALTAN=""
[ -x "$JAVA21" ] || FALTAN="$FALTAN openjdk-21-jre-headless"
command -v mysql >/dev/null || FALTAN="$FALTAN mysql-server"
if [ "$MODO" = nginx ]; then command -v nginx >/dev/null || FALTAN="$FALTAN nginx"; fi
for p in curl python3 openssl; do command -v $p >/dev/null || FALTAN="$FALTAN $p"; done
# Apache ocupa el puerto 80 (en esta VM solo mostraba la página por defecto): se detiene, no se desinstala
if systemctl is-active --quiet apache2; then
    sudo systemctl disable --now apache2
    echo "Apache detenido (el puerto 80 ahora es de nginx). Para regresarlo: sudo systemctl enable --now apache2"
fi
# En modo nginx, un Tomcat de una instalación anterior ocuparía el puerto 80
if [ "$MODO" = nginx ] && systemctl is-active --quiet tomcat; then
    sudo systemctl disable --now tomcat
    echo "Tomcat detenido (modo nginx)."
fi
if [ -n "$FALTAN" ]; then
    # Si otro repositorio de la VM falla (p. ej. una llave vencida), se sigue con los de Ubuntu
    sudo apt-get update -y || echo "Aviso: algún repositorio no se pudo actualizar; se sigue con los demás."
    if ! apt-cache show openjdk-21-jre-headless >/dev/null 2>&1; then
        echo "ERROR: esta versión de Ubuntu no tiene Java 21 (se necesita Ubuntu 22.04 o más nueva)."
        exit 1
    fi
    JAVA_ANTES="$(readlink -f /usr/bin/java 2>/dev/null || true)"
    sudo DEBIAN_FRONTEND=noninteractive apt-get install -y $FALTAN
    # El "java" por defecto de la VM se deja como estaba; el servicio usa Java 21 con ruta completa
    if [ -n "$JAVA_ANTES" ] && [ "$JAVA_ANTES" != "$(readlink -f /usr/bin/java)" ]; then
        sudo update-alternatives --set java "$JAVA_ANTES"
    fi
fi
"$JAVA21" -version 2>&1 | head -1

# ---------------------------------------------------------------------
paso "3/7 Secretos (se generan una sola vez, nadie los escribe a mano)"
if ! sudo test -f "$ENV_FILE"; then
    sudo mkdir -p /etc/geronex
    printf 'DB_USER=geronex_app\nDB_PASSWORD=%s\nJWT_SECRET=%s\n' "$(openssl rand -hex 16)" "$(openssl rand -hex 32)" \
        | sudo tee "$ENV_FILE" >/dev/null
    sudo chmod 600 "$ENV_FILE"
    echo "Creado $ENV_FILE"
fi
# Contraseña elegida por el equipo (si subir_a_azure.ps1 la mandó): reemplaza la generada y se borra el archivo
if [ -f "$DIR/clave_bd.txt" ]; then
    CLAVE_ELEGIDA="$(cat "$DIR/clave_bd.txt")"
    shred -u "$DIR/clave_bd.txt" 2>/dev/null || rm -f "$DIR/clave_bd.txt"
    case "$CLAVE_ELEGIDA" in
        *[\'\"\\\$\`\ ]*|"") echo "ERROR: la contraseña no puede estar vacía ni tener comillas, \\, \$, \` o espacios."; exit 1 ;;
    esac
    sudo sed -i '/^DB_PASSWORD=/d' "$ENV_FILE"
    printf 'DB_PASSWORD=%s\n' "$CLAVE_ELEGIDA" | sudo tee -a "$ENV_FILE" >/dev/null
    echo "Se usará la contraseña elegida para geronex_app."
fi
# Orígenes web permitidos para CORS (la web por nginx no lo necesita, pero no estorba)
sudo sed -i '/^CORS_ORIGENES=/d' "$ENV_FILE"
echo "CORS_ORIGENES=http://${IP_PUBLICA:-localhost},http://localhost:63342,http://localhost:8090" | sudo tee -a "$ENV_FILE" >/dev/null
CLAVE_DB="$(sudo grep '^DB_PASSWORD=' "$ENV_FILE" | cut -d= -f2-)"

# ---------------------------------------------------------------------
paso "4/7 Base de datos"
sudo systemctl enable --now mysql
# Entrar a MySQL como administrador: sin contraseña si root usa auth_socket; si root tiene
# contraseña, con la cuenta de mantenimiento de Ubuntu (debian-sys-maint)
if sudo mysql -e "SELECT 1" >/dev/null 2>&1; then
    mysql_admin() { sudo mysql "$@"; }
elif sudo test -f /etc/mysql/debian.cnf; then
    mysql_admin() { sudo mysql --defaults-file=/etc/mysql/debian.cnf "$@"; }
else
    echo "ERROR: no puedo entrar a MySQL como administrador (root tiene contraseña y no hay /etc/mysql/debian.cnf)."
    exit 1
fi
if ! mysql_admin -N -e "SHOW DATABASES LIKE 'geronex'" | grep -q geronex; then
    for f in 01_esquema_cuentas.sql 03_esquema_negocio.sql 04_datos_ejemplo.sql; do
        echo "Ejecutando $f"
        mysql_admin < "$DIR/db/$f"
    done
else
    echo "La base geronex ya existe: no se borra nada."
fi
# Scripts nuevos (seguros de repetir): imagenes de servicios y catalogo mundial
for f in 06_imagenes_servicio.sql 07_catalogo_mundial.sql; do
    if [ -f "$DIR/db/$f" ]; then echo "Ejecutando $f"; mysql_admin < "$DIR/db/$f" >/dev/null; fi
done
# Mismo permiso que 02_usuario_aplicacion.sql: SELECT, INSERT y UPDATE (sin DELETE)
mysql_admin -e "CREATE USER IF NOT EXISTS 'geronex_app'@'localhost' IDENTIFIED BY '$CLAVE_DB';
               ALTER USER 'geronex_app'@'localhost' IDENTIFIED BY '$CLAVE_DB';
               GRANT SELECT, INSERT, UPDATE ON geronex.* TO 'geronex_app'@'localhost';
               FLUSH PRIVILEGES;"

# ---------------------------------------------------------------------
if [ "$MODO" = nginx ]; then
paso "5/7 Backend (JAR como servicio geronex)"
sudo mkdir -p /opt/geronex
sudo cp "$DIR/geronex-backend.jar" /opt/geronex/geronex-backend.jar
sudo tee /etc/systemd/system/geronex.service >/dev/null <<'EOF'
[Unit]
Description=GERONEX backend (Spring Boot)
After=network.target mysql.service
Requires=mysql.service

[Service]
EnvironmentFile=/etc/geronex/geronex.env
ExecStart=/usr/lib/jvm/java-21-openjdk-amd64/bin/java -Xmx400m -jar /opt/geronex/geronex-backend.jar --server.address=127.0.0.1
DynamicUser=yes
Restart=always
RestartSec=5

[Install]
WantedBy=multi-user.target
EOF
sudo systemctl daemon-reload
sudo systemctl enable geronex >/dev/null 2>&1
sudo systemctl restart geronex
echo -n "Esperando al backend"
for i in $(seq 1 90); do
    if curl -s -m 2 http://127.0.0.1:8080/api/salud | grep -q '"OK"'; then echo " listo."; break; fi
    echo -n "."; sleep 2
    if [ "$i" = 90 ]; then echo; echo "ERROR: el backend no arrancó. Revisa: sudo journalctl -u geronex -n 80"; exit 1; fi
done

fi

# ---------------------------------------------------------------------
if [ "$MODO" = tomcat ]; then
paso "5/7 Backend (Tomcat 11 con el WAR, puerto 80)"
# nginx, Apache o el servicio JAR usarían el puerto 80/8080: se detienen (no se desinstalan)
for otro in nginx apache2 geronex; do
    if systemctl is-active --quiet "$otro"; then sudo systemctl disable --now "$otro"; echo "Detenido: $otro"; fi
done
if [ ! -x /opt/tomcat/bin/catalina.sh ]; then
    # Spring Boot 4 necesita Tomcat 11 (Ubuntu solo trae Tomcat 10): se baja de Apache y se verifica su SHA-512
    VERSION="$(curl -fsS https://dlcdn.apache.org/tomcat/tomcat-11/ | grep -o 'v11\.0\.[0-9]*' | sort -uV | tail -1 | cut -c2-)"
    [ -n "$VERSION" ] || { echo "ERROR: no pude consultar la versión de Tomcat 11 en dlcdn.apache.org"; exit 1; }
    echo "Descargando Tomcat $VERSION"
    URL="https://dlcdn.apache.org/tomcat/tomcat-11/v$VERSION/bin/apache-tomcat-$VERSION.tar.gz"
    (cd /tmp && curl -fsSLO "$URL" && curl -fsSLO "$URL.sha512" && sha512sum -c "apache-tomcat-$VERSION.tar.gz.sha512")
    sudo mkdir -p /opt/tomcat
    sudo tar xzf "/tmp/apache-tomcat-$VERSION.tar.gz" -C /opt/tomcat --strip-components=1
    id tomcat >/dev/null 2>&1 || sudo useradd -r -s /usr/sbin/nologin -d /opt/tomcat tomcat
    sudo rm -rf /opt/tomcat/webapps/ROOT /opt/tomcat/webapps/docs /opt/tomcat/webapps/examples /opt/tomcat/webapps/manager /opt/tomcat/webapps/host-manager
    sudo sed -i 's#<Connector port="8080" protocol="HTTP/1.1"#<Connector port="80" protocol="HTTP/1.1"#' /opt/tomcat/conf/server.xml
    sudo chown -R tomcat:tomcat /opt/tomcat
fi
grep -q '<Connector port="80" protocol="HTTP/1.1"' /opt/tomcat/conf/server.xml || { echo "ERROR: Tomcat no quedó en el puerto 80 (revisa /opt/tomcat/conf/server.xml)"; exit 1; }
sudo tee /etc/systemd/system/tomcat.service >/dev/null <<'UNIDAD'
[Unit]
Description=GERONEX en Apache Tomcat 11
After=network.target mysql.service
Requires=mysql.service

[Service]
User=tomcat
Group=tomcat
# systemd lee los secretos como root y se los pasa a Tomcat como variables de entorno
EnvironmentFile=/etc/geronex/geronex.env
Environment=JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
Environment=CATALINA_HOME=/opt/tomcat
Environment=CATALINA_BASE=/opt/tomcat
Environment=CATALINA_OPTS=-Xmx400m
# Permite usar el puerto 80 sin ser root
AmbientCapabilities=CAP_NET_BIND_SERVICE
ExecStart=/opt/tomcat/bin/catalina.sh run
Restart=always
RestartSec=5

[Install]
WantedBy=multi-user.target
UNIDAD
sudo systemctl daemon-reload
sudo systemctl enable tomcat >/dev/null 2>&1
sudo systemctl stop tomcat || true
sudo rm -rf /opt/tomcat/webapps/ROOT /opt/tomcat/webapps/ROOT.war
sudo install -o tomcat -g tomcat -m 644 "$DIR/geronex.war" /opt/tomcat/webapps/ROOT.war
sudo systemctl start tomcat
echo -n "Esperando a Tomcat (la primera vez descomprime el WAR)"
for i in $(seq 1 120); do
    if curl -s -m 2 http://127.0.0.1/api/salud | grep -q '"OK"'; then echo " listo."; break; fi
    echo -n "."; sleep 2
    if [ "$i" = 120 ]; then echo; echo "ERROR: el backend no arrancó. Revisa: sudo journalctl -u tomcat -n 80  y  /opt/tomcat/logs"; exit 1; fi
done
if sudo ufw status 2>/dev/null | grep -q "Status: active"; then sudo ufw allow 80/tcp; fi
fi

# ---------------------------------------------------------------------
if [ "$MODO" = nginx ]; then
paso "6/7 Web (nginx en el puerto 80)"
sudo mkdir -p "$WEB"
sudo rm -rf "${WEB:?}"/*
sudo cp -r "$DIR/web/." "$WEB/"
sudo tee /etc/nginx/sites-available/geronex >/dev/null <<'EOF'
server {
    listen 80 default_server;
    listen [::]:80 default_server;
    root /var/www/geronex;
    index index.html;

    # La API: nginx la reenvía al backend, así la web y la app usan http://IP/api
    location /api/ {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host $host;
        proxy_set_header Origin "";        # mismo origen: no hace falta CORS
        proxy_read_timeout 60s;
        client_max_body_size 5m;          # fotos de servicios (el backend acepta hasta 2 MB)
    }

    location / {
        try_files $uri $uri/ =404;
        add_header Cache-Control "no-store";
    }
}
EOF
sudo rm -f /etc/nginx/sites-enabled/default
sudo ln -sf /etc/nginx/sites-available/geronex /etc/nginx/sites-enabled/geronex
sudo nginx -t
sudo systemctl enable --now nginx >/dev/null 2>&1
sudo systemctl reload nginx
# Si el firewall de Ubuntu está activo, se abre el 80 (en Azure suele estar apagado)
if sudo ufw status 2>/dev/null | grep -q "Status: active"; then sudo ufw allow 80/tcp; fi
else
paso "6/7 Web: va dentro del WAR (Tomcat la sirve en el puerto 80)"
fi

# ---------------------------------------------------------------------
paso "7/7 Cuentas de demo"
# Con nginx el backend escucha en 8080; con Tomcat en el 80
if [ "$MODO" = nginx ]; then API=http://127.0.0.1:8080/api; else API=http://127.0.0.1/api; fi
# Se crean si todavía no hay ninguna cuenta (también si una corrida anterior se interrumpió)
if [ "$(mysql_admin -N -e "SELECT COUNT(*) FROM geronex.usuario")" = 0 ]; then
    post() { curl -s -m 10 -H 'Content-Type: application/json' "$@"; }
    post -d @"$DIR/semilla/registro_admin.json" "$API/auth/registro" >/dev/null
    post -d @"$DIR/semilla/registro_cliente.json" "$API/auth/registro" >/dev/null
    mysql_admin < "$DIR/db/05_primer_administrador.sql" >/dev/null
    TOKEN="$(post -d @"$DIR/semilla/login_admin.json" "$API/auth/login" | python3 -c 'import sys,json; print(json.load(sys.stdin)["token"])')"
    post -H "Authorization: Bearer $TOKEN" -d @"$DIR/semilla/crear_agente.json" "$API/admin/usuarios" >/dev/null
    post -H "Authorization: Bearer $TOKEN" -d @"$DIR/semilla/crear_responsable.json" "$API/admin/usuarios" >/dev/null
    post -H "Authorization: Bearer $TOKEN" -d @"$DIR/semilla/crear_proveedores.json" "$API/admin/usuarios" >/dev/null
    mysql_admin -e "SELECT u.nombre_usuario, r.nombre AS rol FROM geronex.usuario u JOIN geronex.rol r ON r.id_rol = u.id_rol"
else
    echo "Ya existían: no se crean de nuevo."
    # Cuenta de demo del responsable de proveedores (se agregó después): se crea si falta
    if [ "$(mysql_admin -N -e "SELECT COUNT(*) FROM geronex.usuario WHERE nombre_usuario='proveedor1'")" = 0 ]; then
        post() { curl -s -m 10 -H 'Content-Type: application/json' "$@"; }
        TOKEN="$(post -d @"$DIR/semilla/login_admin.json" "$API/auth/login" | python3 -c 'import sys,json; print(json.load(sys.stdin).get("token",""))' || true)"
        if [ -n "$TOKEN" ]; then
            post -H "Authorization: Bearer $TOKEN" -d @"$DIR/semilla/crear_proveedores.json" "$API/admin/usuarios" >/dev/null
            echo "Creada la cuenta proveedor1 (responsable de proveedores)."
        else
            echo "Aviso: no pude entrar como admin para crear proveedor1; créala desde la web (Administración)."
        fi
    fi
fi

echo
echo "====================================================="
curl -s "$API/salud"; echo
echo "LISTO. Abre en el navegador:  http://${IP_PUBLICA:-<IP pública>}"
echo "====================================================="
