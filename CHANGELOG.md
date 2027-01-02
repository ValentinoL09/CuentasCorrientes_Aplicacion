# Historial del sistema de cuentas corrientes

Cada número de versión enlaza a su publicación en GitHub.

## Versiones publicadas

### [1.2.0](https://github.com/ValentinoL09/CuentasCorrientes_Aplicacion/releases/tag/v1.2.0) — Estabilidad, integridad de datos y mejoras de gestión

#### Gestión diaria

- **Clientes.** Al crear o editar una ficha podés revisar coincidencias y distinguir clientes con el mismo nombre sin mezclar sus saldos.
- **Servicios.** Buscá por número con o sin `#`. Al ajustar precios en lote, revisá qué servicios quedaron fuera del filtro y elegí si querés incluirlos. El detalle de los últimos cambios muestra los importes anteriores y nuevos.
- **Caja diaria.** Buscá una venta por número exacto y combiná esa búsqueda con los filtros de movimientos. Al cambiar de período se limpian los filtros.
- **Cuentas corrientes.** Si corregís un pago y la venta queda saldada, se descarta solo el borrador de esa venta. Los demás quedan disponibles durante la sesión.

#### Respaldos y actualizaciones

- La limpieza automática protege la última copia que superó los controles de recuperación. Antes de restaurar, el sistema revisa las relaciones entre registros, las fechas, los importes, las cantidades y los subtotales.
- La nueva versión comprueba una copia antes de adaptar la base, incluso al llegar desde un actualizador anterior. Si falla el control, el iniciador mantiene la versión previa.
- La revisión de datos explica qué impide completar una actualización. Una reversión del programa conserva la base en uso.

#### Desarrollo y pruebas

- Se separaron las reglas de negocio de los controladores de JavaFX y se centralizó la creación de sus dependencias. La aplicación puede recuperar una conexión cerrada entre operaciones sin repetir una escritura ya iniciada.
- Se incorporaron pruebas de interfaz, controles de arquitectura y mínimos de cobertura con JaCoCo. La [guía de desarrollo](docs/desarrollo.md) explica cómo ejecutarlos.

[Notas completas de la 1.2.0](distribucion/1.2.0.md) · [Guía de uso](docs/uso.md)

### [1.1.0](https://github.com/ValentinoL09/CuentasCorrientes_Aplicacion/releases/tag/v1.1.0) — Respaldos y recuperación

- Historial de copias con fecha, ubicación y recuentos de clientes, ventas y pagos.
- Copias automáticas locales y envío pendiente al reconectar el dispositivo externo.
- Comparación de datos y respaldo previo a la recuperación.

### [1.0.5](https://github.com/ValentinoL09/CuentasCorrientes_Aplicacion/releases/tag/v1.0.5) — Clientes y servicios

- Ficha de cliente con datos de contacto, saldo, últimas ventas y acceso a la cuenta corriente.
- Catálogo con 24 íconos, servicios a cotizar y ajustes de precios por porcentaje.
- Conservación del nombre del servicio en cada venta. Para ventas anteriores se toma el nombre disponible al actualizar.

### [1.0.3](https://github.com/ValentinoL09/CuentasCorrientes_Aplicacion/releases/tag/v1.0.3) — Caja diaria e informe PDF

- Consulta por período de ventas, cobros y saldo pendiente al cierre.
- Distinción entre cobros de ventas del período y de ventas anteriores. Exportación a PDF con elección de nombre y carpeta.

### [1.0.2](https://github.com/ValentinoL09/CuentasCorrientes_Aplicacion/releases/tag/v1.0.2) — Cuentas corrientes

- Consulta de deudas por cliente, vista previa de pagos y corrección de importes sin cambiar la fecha original.
- Borradores de pagos al cambiar de venta dentro de Cuentas corrientes.

### [1.0.1](https://github.com/ValentinoL09/CuentasCorrientes_Aplicacion/releases/tag/v1.0.1) — Historial de ventas

- Búsqueda por cliente, número o detalle y filtros por estado de pago.
