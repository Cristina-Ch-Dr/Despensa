# Kanban de La Despensa

> Actualizado el 15 de diciembre de 2026 con el estado de `develop` en GitHub (PRs #3 a #17 fusionados) y la rama `feature/gestion-productos`, terminada y pendiente de PR.
> Versión interactiva: https://claude.ai/artifact/ERWhrVoTpcQE7PkQBnEipf

Grupos, listas, productos con sugerencias, el nuevo inicio y los avisos ya están en `develop`. El ciclo de la compra (marcar como comprado, editar, quitar y vaciar comprados) está terminado en `feature/gestion-productos`, a falta de commit y PR. Lo siguiente es poner `master` al día.

| Siguiente | En curso | Hecho | P1 pendientes |
|:-:|:-:|:-:|:-:|
| 1 | 1 | 20 | 0 |

Prioridades: **P1** alta · **P2** media · **P3** baja.

## ▶️ Siguiente

Lo que haría a continuación, en este orden.

- **[P2 · Infra] Poner master al día con develop**
  `master` es la rama por defecto en GitHub y solo tiene el commit inicial; todo lo hecho está en `develop`. Un PR de develop a master (o cambiar la rama por defecto) lo arregla.

## 🛠️ En curso

- **[P1 · Producto] Marcar productos como comprados, editarlos y quitarlos** (`feature/gestion-productos`, terminada; falta commit y PR)
  Tocar un producto lo pasa a Comprados (tachado, con quién y cuándo) y tocarlo otra vez lo devuelve; el lápiz abre un diálogo para editar nombre, cantidad, unidad y nota o quitarlo con confirmación; "Vaciar comprados" limpia la lista. API: `PUT/DELETE …/productos/{id}/comprado`, `PUT` y `DELETE …/productos/{id}` y `DELETE …/productos/comprados`, con tests. Falta el icono `edit.svg`.

## 📋 Backlog

Ideas y mejoras para más adelante.

- **[P2 · Producto] Modo compra en el móvil**
  Vista pensada para el súper: botones grandes e ítems agrupados (marcar tocando la fila y tachar al final ya está hecho en la lista).
- **[P2 · Infra] Migraciones con Flyway**
  Sustituir `ddl-auto=update` por migraciones versionadas, ahora que hay tablas nuevas (`lista_anclada`, `producto_catalogo`) y columnas nuevas en `lista`. Las secuencias de `data.sql` ya se ajustan con `setval`.
- **[P2 · Infra] CI en GitHub Actions**
  Ejecutar `mvnw test`, `ng test` y `ng build` en cada PR a develop.
- **[P2 · Seguridad] Límite de intentos de login**
  Sin rate limiting cualquiera puede probar contraseñas sin freno. Basta un contador por IP/email al principio.
- **[P3 · Backend] Quitar @Data de Usuario**
  Grupo, Lista y Producto ya usan `@Getter/@Setter`. `Usuario` sigue con `@Data`: su `toString` recorre `amigos`, y dos amigos mutuos se llaman entre sí hasta un StackOverflowError si alguien lo loguea.
- **[P3 · Producto] Ver cambios de otros miembros al momento**
  Empezar con refresco periódico de la lista abierta y pasar a SSE o WebSocket si hace falta.
- **[P3 · Producto] Eliminar amigo**
  No hay forma de deshacer una amistad. También aceptar automáticamente si la otra persona ya te había enviado una solicitud (hoy da error 409).
- **[P3 · Producto] Perfil de usuario**
  Editar nombre y apellidos y cambiar la contraseña.
- **[P3 · Producto] Plantillas y repetir listas**
  Duplicar una lista (la compra semanal) o guardar una plantilla de evento (barbacoa) para reutilizarla.
- **[P3 · Backend] Pulir contratos de la API**
  Añadir springdoc/OpenAPI como dice ARCHITECTURE.md y una restricción única para solicitudes pendientes (dos clics a la vez crean dos).
- **[P3 · Frontend] Orden en el frontend**
  Añadir ESLint (la guía lo promete y no está instalado) y alinear la guía: ARCHITECTURE.md pide `httpResource` y GUIA_DESARROLLO.md pide Observables, que es lo que se usa.
- **[P3 · Backend] Limpiar código muerto**
  `ContrasenasNoCoincidentesException` sigue sin lanzarse en ningún sitio y la clase `Usuario` del frontend no se usa.

## ✅ Hecho

- [x] **[P1 · Producto] Avisos tipo toast** (PR #17): `AvisosService` y `<app-avisos>` propios. Confirman crear, guardar, borrar, anclar, añadir productos e invitaciones; se van solos a los 4 s y respetan lectores de pantalla.
- [x] **[P1 · Frontend] Inicio con resumen real** (PR #16): listas de todos mis grupos con vista previa de lo pendiente, ancladas arriba (anclaje personal, tabla `lista_anclada`) y las movidas hace poco debajo, más mis grupos en tarjetas pequeñas.
- [x] **[P2 · Frontend] Retoques de front: iconos y barra flotante** (PR #15): todos los iconos de Material Symbols en `assets/icons`, barra flotante para añadir productos y botones redondos.
- [x] **[P1 · Producto] Sugerencias al escribir un producto** (PR #14): primero lo que el grupo ya ha apuntado y después un catálogo de unos 230 productos (`producto_catalogo`), sin distinguir tildes ni mayúsculas.
- [x] **[P1 · Producto] Ver y añadir productos en una lista** (PR #13): página de cada lista con Por comprar y Comprados, y formulario rápido con cantidad, unidad y nota; avisa si el producto ya está pendiente.
- [x] **[P1 · Producto] Listas dentro de un grupo** (PR #12): página de cada grupo (`/app/grupos/:id`) con sus listas: tipo Compra o Evento con fecha opcional, recuento de lo que queda por comprar, y crear, editar y borrar listas desde un diálogo. API `/api/grupos/{id}/listas` con tests.
- [x] **[P2 · Frontend] Retocar el diseño y añadir modo oscuro (incluye móvil y tablet)** (PR #11): modo oscuro con los verdes de la marca y selector Claro / Oscuro / Sistema, barra de navegación inferior en móvil, y arreglos de login, registro y solicitudes en móvil y tablet.
- [x] **[P2 · Producto] Grupos: editar, salir y cancelar invitaciones** (PR #10): botón Ajustes en cada grupo para editar nombre y descripción, cancelar invitaciones pendientes y salir con confirmación. Si sale el último miembro, el grupo se borra con sus listas, productos e invitaciones.
- [x] **[P1 · Backend] Normalizar el email y hacerlo único** (PR #9): el email se guarda sin espacios y en minúsculas, con restricción UNIQUE (`uk_usuario_email`).
- [x] **[P1 · Producto] Grupos: invitar amigos** (PR #8): cualquier miembro invita a sus amigos; la invitación se acepta o se rechaza desde Mis grupos.
- [x] **[P1 · Producto] Grupos: crear y ver mis grupos** (PR #7): todos los miembros son iguales, sin roles.
- [x] **[P1 · Backend] Rediseño del modelo de listas** (PR #6): `Producto` con cantidad, unidad, nota, estado de compra y quién lo creó o compró.
- [x] **[P1 · Seguridad] Mejoras de seguridad de la API** (PR #5): 403 en solicitudes ajenas, CORS en un solo sitio y `@Valid` en login y registro.
- [x] **[P1 · Seguridad] Autenticación JWT y endpoints protegidos** (PR #4): el usuario sale del token (`@UsuarioActual`).
- [x] **[P1 · Frontend] Interceptor de token y guards** (PR #4): `authInterceptor`, `authGuard` e `invitadoGuard`.
- [x] **[P1 · Infra] Arrancar y pasar tests desde cero** (PR #4): `application.properties.example` y tests con H2 en memoria.
- [x] **[P1 · Producto] Solicitudes de amistad y lista de amigos** (PR #3): enviar por email, aceptar, rechazar, cancelar y ver amigos.
- [x] **[P1 · Producto] Registro e inicio de sesión**: BCrypt, pantallas con validación y tests JUnit.
- [x] **[P1 · Frontend] Layout de inicio con sidebar**: shell de `/app` con navegación responsive y cierre de sesión.
- [x] **[P2 · Infra] README y guías de arquitectura**: README, ARCHITECTURE.md y GUIA_DESARROLLO.md.

## 🧱 Cómo está construida

Monorepo con un backend Spring Boot 4.1 (Java 21) en `api/` y un frontend Angular 22 en `frontend/despensa/`, con PostgreSQL debajo. Arquitectura hexagonal ligera en el backend (controladores → puertos → servicios → repositorios Spring Data); componentes standalone, signals y rutas lazy en el frontend. La API exige un JWT y los tests usan H2 en memoria.

```
Angular 22        auth · inicio (listas ancladas) · amigos · grupos → listas → productos · avisos
   ↓ /api/** vía proxy.conf.json
REST + seguridad  Filtro JWT · Auth · Amigos · Grupos · Invitaciones · Listas · Productos · Sugerencias · Inicio
   ↓ puertos
Servicios         Login · Registro · AgregarAmigo · Grupos · InvitacionesGrupo · Listas · Productos · Sugerencias · CargaCatalogo
   ↓ Spring Data JPA
Entidades         Usuario · SolicitudAmistad · InvitacionGrupo · Grupo → Lista → Producto · ListaAnclada · ProductoCatalogo
   ↓
PostgreSQL        ddl-auto=update · datos de ejemplo en BBDD-data/data.sql
```

**Ramas:** todo el trabajo está en `develop` (PRs #1 a #17). `master`, la rama por defecto, sigue solo con el commit inicial.

## 🔍 Mejoras detectadas y su estado

| Tipo | Qué pasa | Dónde | Estado |
|---|---|---|---|
| Infra | La rama por defecto (`master`) solo tiene el commit inicial; quien entre al repo en GitHub no ve nada del trabajo. | master, develop | P2 |
| Bug | `Usuario` sigue con `@Data`: `toString` recursivo a través de `amigos`. | Usuario | P3 |
| Seguridad | El 404 al enviar solicitud revela si un email está registrado (enumeración de usuarios). | AgregarAmigoService.enviarSolicitud | P3 |
| Arquitectura | La documentación del frontend tiene criterios distintos (httpResource frente a Observables). | ARCHITECTURE.md, GUIA_DESARROLLO.md | P3 |
| Resuelto | El email no se normalizaba ni era único. | PR #9 | ✅ |
| Resuelto | API abierta y usuario tomado del cliente. | PR #4 | ✅ |
| Resuelto | Sin validación en login y registro; 400 en vez de 403; CORS duplicado. | PR #5 | ✅ |
| Resuelto | `contextLoads` fallaba sin configuración; se podía entrar a /app sin sesión. | PR #4 | ✅ |
| Resuelto | Modelo de lista sin cantidad ni "comprado"; `@Data` en Grupo, Lista y Producto. | PR #6 | ✅ |
