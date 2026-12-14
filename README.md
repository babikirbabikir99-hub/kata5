# Kata 5 · Balanceo dinámico con NGINX y Consul

NGINX recibe las peticiones y las reparte entre las réplicas de dos
versiones de un catálogo de libros. Cada réplica se registra en Consul
con su identificador, dirección y puerto. Consul comprueba su estado
mediante `/health` y publica las réplicas sanas mediante DNS SRV.

La cabecera `X-Node` identifica la réplica que respondió. El JSON del
catálogo es el mismo para todas las réplicas de una misma versión.

## Entorno

- Java 21 y Maven 3.9.13 para compilar el servicio.
- Docker Desktop con Docker Compose.
- NGINX 1.28 y Consul 2.1.1.

## Cómo compilar y arrancar

Abre una terminal PowerShell en la raíz del proyecto, donde están
`pom.xml` y `compose.yaml`. Con Docker Desktop en marcha, ejecuta:

```powershell
docker compose config --quiet
docker compose up -d --build
docker compose ps
```

Docker compila el código Java con Maven al construir la imagen.
Al arrancar aparecen NGINX, Consul y cuatro réplicas del catálogo.

## Red y rutas

NGINX, Consul y las réplicas comparten la red de Docker Compose.
Desde Windows, NGINX está disponible en `http://localhost:8085` y
la interfaz de Consul en `http://localhost:8500/ui/`. Dentro de la red,
Consul ofrece DNS en el puerto `8600` y cada réplica sirve HTTP en `8080`.

| Ruta pública | Grupo de NGINX | Servicio en Consul | Réplicas iniciales |
| --- | --- | --- | --- |
| `GET /api/v1/libros` | `catalogo_v1` | `catalogo-v1` | `v1-a` y `v1-b` |
| `GET /api/v2/libros` | `catalogo_v2` | `catalogo-v2` | `v2-a` y `v2-b` |

Cada grupo tiene su propia `zone`. NGINX consulta el DNS de Consul mediante
`resolver` y usa `service` con `resolve` para actualizar los destinos a
partir de los registros SRV. El chequeo de salud se ejecuta cada dos
segundos y NGINX conserva la respuesta DNS durante dos segundos.

## Archivos principales

- `Main.java` sirve el catálogo en `/libros`, responde a `/health` y
  registra la réplica en Consul.
- `pom.xml` configura la compilación con Java 21.
- `Dockerfile` compila el servicio y prepara la imagen que ejecutan las réplicas.
- `compose.yaml` define NGINX, Consul y las réplicas.
- `nginx.conf` conecta las rutas públicas con los dos grupos de réplicas.
- `probar.ps1` envía seis peticiones a cada ruta y muestra el estado HTTP,
  la cabecera `X-Node` y el cuerpo de la respuesta.

## Verificación manual

### 1. Reparto inicial

Con los contenedores en marcha, ejecuta:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\probar.ps1
```

En la ruta v1 respondieron `v1-a` y `v1-b`. En la ruta v2 respondieron
`v2-a` y `v2-b`. Todas las peticiones devolvieron `HTTP 200`.
Este es un ejemplo de respuesta de la ruta v1:

```json
{"version":"v1","libros":["La torre","El jardin"]}
```

### 2. Baja de una réplica

```powershell
docker compose stop v1a
Start-Sleep -Seconds 8
powershell -NoProfile -ExecutionPolicy Bypass -File .\probar.ps1
```

La ruta v1 siguió devolviendo `HTTP 200` con `v1-b`. La ruta v2 siguió
repartiendo las peticiones entre `v2-a` y `v2-b`.

### 3. Alta de una réplica nueva

```powershell
docker compose up -d v1c
Start-Sleep -Seconds 8
powershell -NoProfile -ExecutionPolicy Bypass -File .\probar.ps1
```

La ruta v1 empezó a repartir las peticiones entre `v1-b` y `v1-c`.
La ruta v2 conservó sus dos réplicas. Las URL se mantuvieron y NGINX
siguió en marcha durante la baja y el alta.

En total, las 36 peticiones de las tres pruebas devolvieron `HTTP 200`.
Si una réplica recién arrancada todavía no aparece, espera unos segundos
para que se actualicen el chequeo de salud y el DNS, y repite el script.

### Volver al estado inicial

```powershell
docker compose --profile extra down
docker compose up -d
```

## Repeticiones

- **Día 1.** Configuré los dos grupos de réplicas y el descubrimiento por
  DNS SRV. Verifiqué el reparto inicial, la baja de `v1a` y el alta de
  `v1c` con NGINX en marcha.
- **Día 2.** Cambié el puerto público de NGINX de `8085` a `8086` y
  volví a desplegar el proyecto. Verifiqué el reparto inicial, la baja
  de `v1a` y el alta de `v1c` usando las mismas URL en el puerto `8086`
  durante las tres pruebas. NGINX siguió en marcha durante la baja y el alta.
- **Día 3.** Cambié los identificadores de las réplicas y repetí las
  pruebas en el puerto `8086`. En la ruta v1 respondieron inicialmente
  `catalogo-v1-a` y `catalogo-v1-b`. Al parar `v1a`, quedó
  `catalogo-v1-b`, y al arrancar `v1c`, se incorporó `catalogo-v1-c`.
  La ruta v2 siguió repartiendo entre `catalogo-v2-a` y `catalogo-v2-b`
  durante la baja y el alta, con NGINX en marcha.

## Vídeo explicativo

[Ver la defensa de la Kata 5](https://youtu.be/-M6pv_gATgw)