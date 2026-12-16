# Guía de desarrollo

## Propósito

La Despensa es el frontend de una aplicación para organizar listas de la compra compartidas por una familia o por las personas que comparten piso. La colaboración se articula alrededor de grupos, listas y productos.

La aplicación está construida con Angular 22 y componentes standalone. Actualmente están implementadas las pantallas de inicio de sesión y registro, junto con la comunicación básica de autenticación. Los modelos de usuario, grupo, lista y producto ya existen, pero no implican que esas funcionalidades estén implementadas.

Esta guía describe la estructura existente y las convenciones que se deben seguir al incorporar funcionalidades, manteniendo el código sencillo y fácil de ampliar.

## Estructura actual

```text
src/
├── app/
│   ├── app.ts                 # Componente raíz
│   ├── app.html               # Punto de entrada del router y avisos tipo toast
│   ├── app.css
│   ├── app.config.ts          # Proveedores globales de Angular
│   ├── app.routes.ts          # Rutas y carga diferida
│   ├── core/
│   │   ├── layout/
│   │   │   ├── app-layout/    # Banner, navegación lateral y outlet de la app
│   │   │   └── avisos/        # Avisos tipo toast (los pinta la raíz, en todas las pantallas)
│   │   ├── models/            # Tipos y modelos del dominio
│   │   └── services/          # Todos los servicios HTTP, también los de una feature
│   └── features/
│       ├── auth/
│       │   ├── login/
│       │   └── register/
│       ├── home/              # Página inicial dentro del layout
│       ├── grupos/            # Grupos
│       └── amigos/            # Listado y gestión de amistades
│           └── solicitudes/   # Envío y respuesta de solicitudes
├── assets/                    # Recursos estáticos
├── environments/              # Configuración de entorno
├── main.ts                    # Arranque de la aplicación
└── styles.css                 # Estilos y variables globales
```

Los componentes de login y registro viven juntos bajo `features/auth` y se cargan de forma diferida desde `app.routes.ts`; permanecen fuera del layout de la aplicación. La zona `/app` carga `core/layout/app-layout`, cuyo `RouterOutlet` muestra sus páginas hijas. La ruta inicial carga `features/home`. Cada pantalla mantiene su TypeScript, plantilla y estilos junto a su funcionalidad. `core` contiene elementos compartidos a nivel de aplicación, no componentes pertenecientes a una pantalla concreta.

## Estructura al añadir funcionalidades

Organiza el código por funcionalidad. Mantén cada componente, plantilla, estilos, tipos y lógica específica cerca de la funcionalidad que los utiliza.

```text
src/app/
├── core/
│   ├── guards/
│   ├── interceptors/
│   ├── layout/
│   ├── models/
│   └── services/
├── features/
│   ├── auth/
│   ├── groups/
│   ├── lists/
│   └── products/
├── shared/                    # Solo piezas reutilizadas por varias features
└── app.routes.ts
```

Esta estructura es una guía de crecimiento, no una invitación a crear carpetas vacías por adelantado. Crea una feature cuando su funcionalidad empiece a existir. Si una pieza solo sirve a una feature, déjala allí; muévela a `shared` o `core` únicamente cuando tenga un uso realmente transversal.

## Responsabilidades

- **Componentes de pantalla:** coordinan la interacción, el estado de presentación y los formularios. Evita poner en ellos detalles de transporte HTTP o reglas de negocio reutilizables.
- **Servicios:** encapsulan las llamadas HTTP y las operaciones compartidas de una funcionalidad. Inyecta dependencias con `inject()` y sigue el patrón observable de `HttpClient` ya usado por `AuthService`.
- **Modelos:** define tipos explícitos para las entidades, los resúmenes y los contratos de API. Usa formas de resumen para relaciones cuando no se necesite cargar la entidad completa, evitando referencias circulares y respuestas innecesariamente grandes.
- **Rutas:** registra las pantallas en `app.routes.ts` y conserva la carga diferida con `loadComponent` para las nuevas páginas standalone.
- **Estilos:** centraliza tokens y patrones reutilizables (títulos, campos, botones, mensajes y tarjetas de autenticación) en `src/styles.css`; deja allí también los colores y estados comunes. Mantén en cada componente la disposición y los detalles propios de su pantalla.
- **Colores y modo oscuro:** usa siempre las variables de `src/styles.css` (`--surface`, `--forest`, `--muted`, `--line`, `--green-strong`, `--on-primary`, `--danger`...) y nunca colores escritos a mano. Cada variable define su valor claro y oscuro con `light-dark()`, así que una pantalla que solo use variables funciona en los dos temas sin código extra. El tema lo gestiona `TemaService` (`core/services`) con el atributo `data-theme` de `<html>`.
- **Iconos:** todos son ficheros de `src/assets/icons` (Google Material Symbols *Rounded*, relleno desactivado, peso 400, 24 px); no metas SVG en línea ni caracteres como `+`, `×` o `→` como icono. Cada fichero tiene su clase en el catálogo de `styles.css` (`icono--` + nombre del fichero con guiones) y se pinta con la clase global `.icono`: `<span class="icono icono--mas" aria-hidden="true"></span>`. Toman el color del texto y cambian con el tema, así que el color del fichero da igual; no uses `<img>`. Tamaños: por defecto 1,25rem, `icono--sm` (1rem) e `icono--xs` (0,875rem). Para añadir uno nuevo: descárgalo con ese estilo, guárdalo en la carpeta y añade su clase al catálogo.
- **Botones redondos:** para acciones de solo icono usa `.button-round` con `--primary` (verde, icono blanco) o `--secondary` (claro), siempre con `aria-label`.
- **Diseño responsive:** diseña y revisa siempre cada página en móvil además de escritorio. En pantallas pequeñas, evita alturas mínimas, centrados verticales o espacios forzados que separen la navegación del contenido; comprueba que el contenido comienza inmediatamente después de la cabecera y que no aparecen huecos innecesarios. En móvil la navegación es una barra fija inferior: el layout ya reserva su espacio al final del contenido. Los botones y controles táctiles deben medir al menos 44 px (2.75rem) de alto.

## Añadir páginas al layout

El shell de `/app` está en `core/layout/app-layout`; su `RouterOutlet` es el área principal y la navegación se define en `navigationItems` de `app-layout.ts`. Para añadir una página:

1. Crea su componente standalone dentro de `features/<funcionalidad>/` y cárgalo de forma diferida como ruta hija de `app` en `app.routes.ts`:

   ```ts
   {
     path: 'grupos',
     loadComponent: () => import('./features/groups/groups').then((module) => module.Groups),
   }
   ```

2. Añade el enlace correspondiente a `navigationItems` en `app-layout.ts`:

   ```ts
   { label: 'Grupos', route: '/app/grupos', exact: false }
   ```

   Usa `exact: true` para una página con una única ruta y `false` cuando el enlace deba seguir activo en rutas descendientes. El enlace solo debe incorporarse cuando su ruta exista.

El banner, el sidebar responsive, el enlace para saltar al contenido y la zona principal se mantienen en el layout. Login y registro continúan fuera de `/app` para no mostrar navegación de la zona de compras en los formularios de autenticación. `/app/amigos` muestra la lista de amigos y `/app/amigos/solicitudes` gestiona sus solicitudes.

## Convenciones de implementación

1. Usa componentes standalone, tipos estrictos y nombres claros en español para los conceptos de dominio existentes (por ejemplo, `Usuario`, `Grupo`, `Lista` y `Producto`).
2. Mantén el estado local de interfaz cerca de la pantalla; para estado reactivo local sigue el uso de `signal` ya presente en autenticación.
3. Mantén las responsabilidades separadas: la pantalla recoge y valida la entrada, el servicio coordina la petición y los modelos describen los datos. No dupliques reglas entre pantallas sin una razón clara.
4. Tipifica las peticiones y respuestas con contratos explícitos. No uses `unknown` como contrato definitivo cuando se conozca la forma real de la respuesta del backend.
5. Para navegación interna, usa el router de Angular (`RouterLink`/`Router`) en vez de provocar una navegación completa con enlaces HTML. Al añadir rutas privadas, centraliza la comprobación de sesión en un guard; evita repetirla en cada pantalla.
6. Usa `environment.apiUrl` como base de la API. En desarrollo, `proxy.conf.json` reenvía `/api/**` a `http://localhost:8080`; no fijes esa URL en servicios o componentes.
7. Conserva estados de carga y mensajes de error explícitos para las peticiones. No ocultes errores ni conviertas fallos HTTP en respuestas aparentemente correctas.
   Para confirmar que una acción ha salido bien ("Lista creada", "Producto añadido") usa `AvisosService.mostrar(mensaje)`: saca un aviso tipo toast que se va solo a los 4 segundos (se para con el ratón o el foco encima) y se anuncia al lector de pantalla. No añadas párrafos de éxito en la página. Los errores no van en avisos: se quedan junto al formulario o la acción que ha fallado para que no desaparezcan. Dentro de un diálogo que sigue abierto (por ejemplo, "Cambios guardados" en los ajustes del grupo) el mensaje se queda en el diálogo, porque el aviso quedaría detrás.
   Las acciones muy repetidas cuyo resultado ya se ve en pantalla, como marcar un producto como comprado, no sacan aviso: se aplican al momento y, si la API falla, se deshacen y el error se explica junto a la lista.
   Para borrar o quitar algo, pide confirmación en la propia pantalla o diálogo con la caja roja de `features/grupos/confirmar-borrado.css` ("¿Quitar…?" con "No" y "Sí, quitar"), en vez de `confirm()` del navegador.
8. Mantén la accesibilidad existente: etiquetas asociadas a controles, nombres accesibles para botones, errores perceptibles y estados anunciados cuando sea necesario.

## API y autenticación actuales

`AuthService` ofrece `login` y `register` en `/api/auth/login` y `/api/auth/register`. La respuesta actual del backend contiene `usuarioId`, `nombre`, `apellidos` y `email`; el servicio conserva el ID en `sessionStorage` para las operaciones que necesitan identificar al usuario. Si la respuesta contiene un token, también lo guarda y lo expone mediante un `signal`; `logout()` elimina ambos datos. Login y registro gestionan actualmente su propio estado de envío y sus mensajes.

El cierre de sesión actual es local: elimina el token y el ID de usuario del navegador y redirige a `/login`; no requiere un endpoint si el backend usa JWT sin estado. Un endpoint de logout solo sería necesario si el servidor debe revocar o invalidar tokens.

Todos los servicios HTTP se guardan en `core/services`, incluidos los específicos de una feature. Las vistas y la lógica de presentación se mantienen junto a su funcionalidad.

`AmigosService`, en `core/services`, ofrece las operaciones de amistades del backend:

- `GET /api/amigos?usuarioId={id}` para listar amigos.
- `GET /api/amigos/solicitudes?usuarioId={id}&estado=PENDIENTE&direccion=RECIBIDAS|ENVIADAS` para las bandejas de solicitudes pendientes.
- `POST /api/amigos/solicitudes` para enviar una solicitud (`solicitanteId`, `emailDestinatario`).
- `POST /api/amigos/solicitudes/{solicitudId}/aceptar` y `.../{solicitudId}/rechazar` para responder (`destinatarioId`).
- `DELETE /api/amigos/solicitudes/{solicitudId}?solicitanteId={id}` para cancelar una solicitud enviada pendiente.

La pantalla `/app/amigos` lista los amigos y enlaza con `/app/amigos/solicitudes`; el enlace muestra un contador cuando hay solicitudes recibidas pendientes. La pantalla de solicitudes permite enviar, aceptar, rechazar y cancelar solicitudes. Cada respuesta de solicitud incluye los resúmenes de solicitante y destinatario (`usuarioId`, nombre, apellidos y email) para identificar a las personas directamente en las bandejas.

Antes de ampliar la autenticación, confirma con el contrato real del backend la forma de la respuesta y las necesidades de sesión. No asumas que existe una sesión de usuario completa porque haya un token almacenado. Si se incorporan peticiones autenticadas, concentra la adición del token en un interceptor y decide el comportamiento de rutas protegidas de forma coherente. No guardes secretos ni credenciales en el código fuente.

## Funcionalidades futuras

Como orientación, una ampliación gradual puede seguir este orden:

1. Completar el estado de sesión, la salida y la navegación hacia la zona privada.
2. Incorporar grupos y membresías, que definen con quién se comparten recursos.
3. Incorporar listas asociadas a un grupo.
4. Incorporar productos dentro de listas y las acciones necesarias para coordinarlos entre miembros.

Cada paso debe apoyarse en los contratos y endpoints disponibles en el backend. No se debe representar como funcionalidad terminada aquello que solo tenga un modelo o una ruta prevista.

## Ejecución y validación

Desde `frontend/despensa`:

```bash
npm start
npm run build
```

El servidor de desarrollo queda disponible normalmente en `http://localhost:4200`; las peticiones `/api` usan el proxy local configurado en `proxy.conf.json`. Usa la compilación para comprobar errores de integración y tipos.

**No crear ni ejecutar tests para este proyecto.** El repositorio puede contener archivos `.spec.ts` o configuración generada por Angular; esta preferencia no requiere borrarlos ni añadir nuevos. No incluyas pasos de testing en el flujo de desarrollo.
