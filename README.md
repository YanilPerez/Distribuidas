# PachaymiStore — Sistema de Venta de Ropas
## Arquitectura Distribuida con Spring Cloud

```
config-repo (archivos YAML externos)
     │
     ▼
config-server  :7071   ← lee config-repo por filesystem (perfil native)
     │
     ▼
registry-server :7081  ← Eureka Server (service discovery)
     │
     ├── ms-acopio    :8081  ← artesanos, lotes de compra
     ├── ms-inventario :8082  ← prendas, categorías, inspección de calidad
     └── ms-ventas    :8083  ← clientes, pedidos, detalles (usa Feign → ms-inventario)
           │
           ▼
      gateway :7091   ← punto de entrada único (Spring Cloud Gateway / WebFlux)
```

---

## Estructura de carpetas

```
sistema-ventas-ropa/
├── infra-main/
│   ├── config-server/        → Puerto 7071 · @EnableConfigServer
│   ├── registry-server/      → Puerto 7081 · @EnableEurekaServer
│   ├── gateway/              → Puerto 7091 · Spring Cloud Gateway WebFlux
│   └── config-repo/          → YAMLs externos por servicio y perfil
├── ms-acopio/                → Puerto 8081
├── ms-inventario/            → Puerto 8082
└── ms-ventas/                → Puerto 8083 (Feign → ms-inventario)
```

---

## Orden de arranque (local / dev)

> ⚠️ Respeta este orden. Los servicios de negocio deben arrancar DESPUÉS del registry-server
> para que Eureka registre correctamente cada instancia.

### 1. config-server

```bash
cd infra-main/config-server
mvn spring-boot:run
# Disponible en: http://localhost:7071
# Verifica: http://localhost:7071/ms-ventas/dev
```

### 2. registry-server

```bash
cd infra-main/registry-server
mvn spring-boot:run
# Dashboard Eureka: http://localhost:7081
```

### 3. Microservicios de negocio (en cualquier orden, en terminales separadas)

```bash
# Terminal A
cd ms-acopio/ms-acopio
mvn spring-boot:run

# Terminal B
cd ms-inventario/ms-inventario
mvn spring-boot:run

# Terminal C
cd ms-ventas/ms-ventas
mvn spring-boot:run
```

### 4. gateway

```bash
cd infra-main/gateway
mvn spring-boot:run
# Disponible en: http://localhost:7091
```

---

## Variables de entorno útiles

| Variable             | Default                        | Descripción                              |
|----------------------|--------------------------------|------------------------------------------|
| `CONFIG_SERVER_URL`  | `http://localhost:7071`        | URL del config-server                    |
| `EUREKA_URL`         | `http://localhost:7081/eureka/`| URL del registry-server                  |
| `CONFIG_REPO_LOCATION` | `file:../config-repo`        | Ruta al directorio config-repo           |

Para producción, las variables de base de datos se inyectan así:
`DB_ACOPIO_URL`, `DB_ACOPIO_USER`, `DB_ACOPIO_PASSWORD`, etc.

---

## Rutas del Gateway

Todas las peticiones pasan por `http://localhost:7091`:

| Servicio       | Ruta Gateway                          | Servicio destino       |
|----------------|---------------------------------------|------------------------|
| ms-acopio      | `/api/v1/artesanos/**`               | lb://MS-ACOPIO :8081   |
| ms-acopio      | `/api/v1/lotes/**`                   | lb://MS-ACOPIO :8081   |
| ms-inventario  | `/api/v1/prendas/**`                 | lb://MS-INVENTARIO :8082|
| ms-inventario  | `/api/v1/categorias/**`              | lb://MS-INVENTARIO :8082|
| ms-inventario  | `/api/v1/inspecciones/**`            | lb://MS-INVENTARIO :8082|
| ms-ventas      | `/api/v1/clientes/**`                | lb://MS-VENTAS :8083   |
| ms-ventas      | `/api/v1/pedidos/**`                 | lb://MS-VENTAS :8083   |
| ms-ventas      | `/api/v1/detalles/**`               | lb://MS-VENTAS :8083   |

### Swagger UI por servicio (vía gateway)

| Servicio       | Swagger UI                                          |
|----------------|-----------------------------------------------------|
| ms-acopio      | http://localhost:7091/acopio/swagger-ui/index.html  |
| ms-inventario  | http://localhost:7091/inventario/swagger-ui/index.html |
| ms-ventas      | http://localhost:7091/ventas/swagger-ui/index.html  |

O directamente (sin gateway):

- http://localhost:8081/swagger-ui/index.html
- http://localhost:8082/swagger-ui/index.html
- http://localhost:8083/swagger-ui/index.html

---

## Comunicación Feign: ms-ventas → ms-inventario

**Cliente:** `InventarioClient` en `ms-ventas/client/`

**Método expuesto:**
```
GET /api/v1/prendas/{id}  →  PrendaResponse
```

**Lógica en `DetallePedidoServiceImpl.crear()`:**
- Si `precioUnitario` es `null` en el request → llama a ms-inventario y autocompleta el precio.
- Si `precioUnitario` está presente → valida que la prenda exista (soft validation, no bloquea si ms-inventario está caído).
- **Degradación elegante:** si ms-inventario no responde y el precio fue enviado, el detalle se guarda igual con un log de advertencia.

---

## Archivos modificados vs creados

### ✅ CREADOS (nuevos)
```
infra-main/config-server/pom.xml
infra-main/config-server/src/.../ConfigServerApplication.java
infra-main/config-server/src/main/resources/application.yml

infra-main/registry-server/pom.xml
infra-main/registry-server/src/.../RegistryServerApplication.java
infra-main/registry-server/src/main/resources/application.yml

infra-main/gateway/pom.xml
infra-main/gateway/src/.../GatewayApplication.java
infra-main/gateway/src/main/resources/application.yml

infra-main/config-repo/ms-acopio-dev.yml
infra-main/config-repo/ms-acopio-prod.yml
infra-main/config-repo/ms-inventario-dev.yml
infra-main/config-repo/ms-inventario-prod.yml
infra-main/config-repo/ms-ventas-dev.yml
infra-main/config-repo/ms-ventas-prod.yml
infra-main/config-repo/gateway-dev.yml
infra-main/config-repo/gateway-prod.yml
infra-main/config-repo/registry-server-dev.yml
infra-main/config-repo/registry-server-prod.yml

ms-ventas/src/main/java/.../client/InventarioClient.java
ms-ventas/src/main/java/.../client/PrendaResponse.java
```

### ✏️ MODIFICADOS (ajustados)
```
ms-acopio/src/main/resources/application.yml     → Eureka enabled: true
ms-inventario/src/main/resources/application.yml → Eureka enabled: true
ms-ventas/src/main/resources/application.yml     → Eureka enabled: true + inventario.service.url
ms-ventas/pom.xml                                → + openfeign + loadbalancer
ms-ventas/src/main/java/.../MsVentasApplication.java → + @EnableFeignClients
ms-ventas/src/main/java/.../service/impl/DetallePedidoServiceImpl.java → + InventarioClient
```

---

## Notas técnicas

- **Spring Boot 3.5.12 + Spring Cloud 2025.0.1** — versiones consistentes con el proyecto original.
- **Gateway usa WebFlux** (reactivo). No incluye `spring-boot-starter-web` — son incompatibles.
- **Feign + Eureka** requiere `spring-cloud-starter-loadbalancer`. Ya incluido en el pom.xml de ms-ventas.
- **`eureka.client.enabled: false`** fue eliminado de los application.yml de los microservicios. Ahora Eureka está activo por defecto; si el registry-server no está corriendo, el servicio simplemente reintenta en background sin caerse.
- **Flyway** no fue tocado. Las migraciones SQL siguen funcionando igual.
- **`ddl-auto: validate`** se mantiene en todos los servicios.
- **Secretos**: en dev los valores están hardcodeados en config-repo/\*-dev.yml. En prod todo viene de variables de entorno (\*-prod.yml).
