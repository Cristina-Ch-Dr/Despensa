# 🛒 La Despensa

**La Despensa** es una aplicación web para hacer la compra de forma compartida. Está pensada para que las personas con las que vives, o tu familia, tengáis las listas de la compra en un mismo sitio. Así, quien vaya al súper sabe qué hace falta y no se olvida nada.

> 🚧 **Proyecto en desarrollo.** La app todavía no está terminada. Más abajo tienes [qué funciona ya y qué falta](#-estado-del-proyecto).

---

## 💡 ¿Para qué sirve?

- **Compartir la compra de casa.** Compañeros de piso, parejas o familias apuntan lo que falta en una lista común. Quien vaya a comprar lo ve todo y va marcando lo que coge.
- **Organizar por tiendas.** Puedes tener una lista para el supermercado, otra para la frutería, otra para la droguería... Cada producto va a la tienda donde lo compras.
- **Llevar varias compras a la vez.** Por ejemplo, una madre que hace la compra de su casa y también la de su hijo universitario, que vive fuera. Cada casa tiene su grupo y sus listas, y nada se mezcla.
- **Evitar duplicados y olvidos.** Todos ven la misma lista actualizada, así que nadie compra dos veces la leche ni se olvida del papel higiénico.

### Conceptos principales

| Concepto | Qué es |
|---|---|
| **Usuario** | La persona registrada en la app. |
| **Amigos** | Usuarios con los que has conectado mediante una solicitud de amistad. Puedes invitarlos a tus grupos. |
| **Grupo** | Un hogar o un conjunto de personas que comparten compras (por ejemplo: *Casa*, *Piso de Madrid*, *Viaje de verano*). Todos sus miembros tienen el mismo poder: cualquiera puede editarlo, invitar a sus amigos (que entran al aceptar la invitación) o cancelar una invitación pendiente. Cada uno puede salir cuando quiera; si sale el último miembro, el grupo se borra con sus listas. |
| **Lista** | Una lista dentro de un grupo. Puede ser de **compra** (la habitual: *Compra semanal*, *Mercadona*, *Limpieza*) o un **evento** puntual con fecha opcional (*Barbacoa del sábado*, *Cumpleaños de Leo*). Su nombre no se repite dentro del grupo y cualquier miembro puede crearla, editarla o borrarla. |
| **Producto** | Algo apuntado en una lista: nombre, cantidad y unidad opcionales y una nota. Guarda quién lo añadió y, cuando se compra, quién lo compró y cuándo. |

---

## 🧱 Tecnologías

| Parte | Tecnología |
|---|---|
| Backend (`api/`) | Java 21 · Spring Boot 4.1 · Spring Web · Spring Data JPA · Spring Security · Bean Validation · Lombok |
| Base de datos | PostgreSQL |
| Frontend (`frontend/despensa/`) | Angular 22 (componentes standalone, signals, lazy loading) |
| Tests | JUnit (backend) · Vitest (frontend) |

---

## 📁 Estructura del repositorio

```
Despensa/
├── api/                 # Backend Spring Boot (arquitectura hexagonal)
│   └── src/main/java/com/pabei/Despensa/
│       ├── application/     # Servicios con la lógica de negocio
│       ├── domain/          # Modelos, DTOs, puertos, repositorios y excepciones
│       └── infrastructure/  # Controladores REST, configuración (CORS, seguridad) y manejo de errores
├── frontend/
│   ├── ARCHITECTURE.md  # Decisiones y convenciones del frontend
│   └── despensa/        # Aplicación Angular
│       └── src/app/
│           ├── core/        # Layout, modelos y servicios compartidos
│           └── features/    # Pantallas: auth, home, grupos, amigos...
└── BBDD-data/
    └── data.sql         # Datos de ejemplo para la base de datos
```

---

## 🚀 Cómo arrancarlo en local

### Requisitos

- Java 21
- Node.js y npm (versión compatible con Angular 22)
- PostgreSQL

### 1. Base de datos

Crea una base de datos llamada `Despensa` en PostgreSQL:

```sql
CREATE DATABASE "Despensa";
```

Las tablas se crean solas al arrancar el backend (`spring.jpa.hibernate.ddl-auto=update`). Si quieres datos de ejemplo, ejecuta después `BBDD-data/data.sql`.

> `ddl-auto=update` añade tablas y columnas, pero no borra ni transforma las que ya existen. Si cambia el modelo de una tabla con datos (como pasó con `producto`), hay que ajustarla a mano antes de arrancar.

### 2. Backend

Revisa en `api/src/main/resources/application.properties` el usuario y la contraseña de tu PostgreSQL y arranca la API:

```bash
cd api
./mvnw spring-boot:run
```

La API queda escuchando en `http://localhost:8080`.

### 3. Frontend

```bash
cd frontend/despensa
npm install
npm start
```

La app se abre en `http://localhost:4200`. Las llamadas a `/api/**` se redirigen al backend mediante `proxy.conf.json`.

### Tests

```bash
cd api && ./mvnw test
```

```bash
cd frontend/despensa && npm test
```

---

## 🔌 Endpoints disponibles

| Método | Ruta | Descripción |
|---|---|---|
| `POST` | `/api/auth/register` | Registrar un usuario nuevo |
| `POST` | `/api/auth/login` | Iniciar sesión |
| `GET` | `/api/amigos` | Ver mis amigos |
| `GET` | `/api/amigos/solicitudes` | Ver solicitudes de amistad |
| `POST` | `/api/amigos/solicitudes` | Enviar una solicitud de amistad |
| `POST` | `/api/amigos/solicitudes/{id}/aceptar` | Aceptar una solicitud |
| `POST` | `/api/amigos/solicitudes/{id}/rechazar` | Rechazar una solicitud |
| `DELETE` | `/api/amigos/solicitudes/{id}` | Cancelar o eliminar una solicitud |
| `GET` | `/api/grupos` | Ver mis grupos |
| `GET` | `/api/grupos/{id}` | Ver un grupo del que soy miembro |
| `POST` | `/api/grupos` | Crear un grupo |
| `PUT` | `/api/grupos/{id}` | Editar el nombre y la descripción de un grupo |
| `POST` | `/api/grupos/{id}/salir` | Salir de un grupo (si eras el último miembro, el grupo se borra) |
| `POST` | `/api/grupos/{id}/invitaciones` | Invitar a amigos a un grupo |
| `GET` | `/api/grupos/{id}/invitaciones` | Ver las invitaciones pendientes de un grupo |
| `GET` | `/api/grupos/invitaciones` | Ver las invitaciones a grupos que he recibido |
| `POST` | `/api/grupos/invitaciones/{id}/aceptar` | Aceptar una invitación y entrar en el grupo |
| `POST` | `/api/grupos/invitaciones/{id}/rechazar` | Rechazar una invitación |
| `DELETE` | `/api/grupos/invitaciones/{id}` | Cancelar una invitación pendiente (cualquier miembro del grupo) |
| `GET` | `/api/grupos/{id}/listas/{listaId}` | Ver una lista con el recuento de sus productos |
| `GET` | `/api/grupos/{id}/listas` | Ver las listas de un grupo con el recuento de sus productos (primero los próximos eventos) |
| `POST` | `/api/grupos/{id}/listas` | Crear una lista de compra o un evento |
| `PUT` | `/api/grupos/{id}/listas/{listaId}` | Editar el nombre, la descripción, el tipo o la fecha de una lista |
| `DELETE` | `/api/grupos/{id}/listas/{listaId}` | Borrar una lista con sus productos |
| `PUT` | `/api/grupos/{id}/listas/{listaId}/anclaje` | Anclar una lista en mi inicio (solo para mí) |
| `DELETE` | `/api/grupos/{id}/listas/{listaId}/anclaje` | Quitar una lista de mi inicio |
| `GET` | `/api/inicio/listas` | Listas del inicio: primero las que he anclado y después hasta 6 con actividad reciente, con una vista previa de lo que queda por comprar |
| `GET` | `/api/grupos/{id}/listas/{listaId}/productos` | Ver los productos de una lista (primero lo pendiente y después lo comprado, de lo último comprado a lo primero) |
| `POST` | `/api/grupos/{id}/listas/{listaId}/productos` | Añadir un producto (409 si ya está apuntado y sin comprar) |
| `PUT` | `/api/grupos/{id}/listas/{listaId}/productos/{productoId}` | Editar nombre, cantidad, unidad y nota (409 si queda igual que otro pendiente) |
| `PUT` | `/api/grupos/{id}/listas/{listaId}/productos/{productoId}/comprado` | Marcarlo como comprado: guarda quién y cuándo (repetirlo no cambia nada) |
| `DELETE` | `/api/grupos/{id}/listas/{listaId}/productos/{productoId}/comprado` | Devolverlo a lo pendiente (409 si ya se ha vuelto a apuntar otro igual) |
| `DELETE` | `/api/grupos/{id}/listas/{listaId}/productos/{productoId}` | Quitar un producto de la lista |
| `DELETE` | `/api/grupos/{id}/listas/{listaId}/productos/comprados` | Vaciar lo comprado de la lista |
| `GET` | `/api/grupos/{id}/listas/{listaId}/productos/sugerencias?texto=` | Sugerir nombres al escribir: primero el historial del grupo y después el catálogo de productos comunes |

---

## 📌 Estado del proyecto

### ✅ Hecho

- Registro e inicio de sesión (backend, frontend y tests). El email identifica a cada usuario: es único y no distingue mayúsculas ni espacios.
- Layout principal con cabecera y barra lateral en ordenador y tablet, y barra de navegación inferior en móvil.
- Modo claro y oscuro: sigue al sistema y se puede fijar desde la cabecera (Claro / Oscuro / Sistema).
- Diseño responsive revisado en móvil, tablet y ordenador.
- Amigos: enviar, aceptar, rechazar y ver solicitudes, y ver la lista de amigos.
- Modelo de datos de grupos, listas y productos.
- Grupos: crear grupos, ver mis grupos, editarlos, salir de ellos e invitar a amigos (la invitación se acepta, se rechaza o se cancela).
- Listas: página de cada grupo con sus listas de compra y eventos, y crear, editar y borrar listas.
- Productos: página de cada lista con lo que queda por comprar y lo comprado, y añadir productos con cantidad, unidad y nota.
- Gestionar productos: tocar un producto lo marca como comprado (tachado en Comprados, con quién y cuándo) y tocarlo otra vez lo devuelve; el lápiz abre un diálogo para editarlo o quitarlo (con confirmación), y "Vaciar comprados" limpia la lista de una vez.
- Inicio: las listas de todos mis grupos en grande, con una vista previa de los primeros productos por comprar; arriba las que he anclado (el anclaje es de cada usuario, tabla `lista_anclada`) y debajo las que se han movido hace poco. Debajo, mis grupos en tarjetas pequeñas.
- Sugerencias al escribir un producto (desde 2 letras): primero lo que el grupo ya ha apuntado antes y después un catálogo de unos 230 productos comunes. El catálogo vive en la tabla `producto_catalogo`; al arrancar, la API añade los productos de `api/src/main/resources/catalogo-productos.json` que aún no estén (nunca borra ni cambia los que ya hay). No distingue tildes ni mayúsculas.
- Avisos tipo toast: al crear, guardar, borrar, anclar, añadir un producto o gestionar solicitudes e invitaciones sale un aviso pequeño que se va solo (bajo la cabecera, a la derecha, en ordenador y tablet, arriba en móvil). Los errores siguen junto a lo que ha fallado.

### 🛠️ Pendiente

- [ ] Perfil de usuario.
- [ ] Modo compra en el móvil para usarla cómodamente en el súper.

---

## 👥 Autoría

Proyecto desarrollado por Cristina-Ch-Dr.
