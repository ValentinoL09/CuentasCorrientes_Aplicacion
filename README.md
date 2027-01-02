<h1 align="center">Multigráfica Alvear</h1>

<p align="center">
  <strong>Ventas, cuentas corrientes y caja diaria para una gráfica.</strong><br>
  Aplicación de escritorio para Windows con una base de datos local.
</p>

<p align="center">
  <code>Java 17</code> · <code>JavaFX</code> · <code>SQLite</code> · <code>Maven Wrapper</code>
</p>

<p align="center">
  <a href="#un-pago-mal-cargado">Caso de uso</a> ·
  <a href="#galería">Galería</a> ·
  <a href="#diseño-de-ventas">Diseño de ventas</a> ·
  <a href="#probar-y-compilar">Probar en Windows</a> ·
  <a href="CHANGELOG.md">Historial de versiones</a>
</p>

![Menú principal con accesos a ventas, cuentas, caja, clientes, servicios y respaldos. Hay tres clientes con saldo pendiente.](docs/capturas/inicio.png)

*Capturas de la aplicación con clientes e importes ficticios en pesos argentinos.*

Desarrollé este sistema para que en el mostrador de Multigráfica Alvear puedan registrar un trabajo, cobrarlo en varias entregas y saber cuánto queda pendiente al cerrar la caja.

## Un pago mal cargado

Taller Sur encarga un ploteo de vidriera de **$100.000** y deja una seña de **$60.000**. Por error, la venta se registra como saldada y desaparece de la lista de deudas.

En **Cuentas corrientes** se puede buscar la venta saldada y corregir el pago original. Antes de guardar, el sistema muestra cómo quedarán el saldo de la venta y la deuda total del cliente.

<p align="center">
  <img src="docs/capturas/dialogo.png" width="400" alt="Vista previa de la corrección de un pago de 100.000 a 60.000 pesos. El saldo pasa a 40.000 pesos.">
</p>

Al confirmar, la venta vuelve a figurar con **$40.000 pendientes**. El pago conserva su número y su fecha. La corrección afecta la caja del día en que se recibió el dinero.

<details>
<summary><strong>Comparar la cuenta antes y después</strong></summary>

**Antes.** La venta 5 figura saldada y la deuda del cliente es cero.

![Taller Sur antes del cambio, con 100.000 pesos pagados](docs/capturas/antes.png)

**Después.** El pago 5 conserva su fecha. Quedan $40.000 por cobrar.

![La misma venta después del cambio, con 60.000 pesos pagados y 40.000 pendientes](docs/capturas/despues.png)

</details>

**¿Qué pasa si falla la auditoría?** [PagoDAO](src/main/java/com/alvear/multigraficaalvear/daos/PagoDAO.java) guarda el pago, el acumulado de la venta y el registro de auditoría en una sola transacción. Una [prueba de integración](src/test/java/com/alvear/multigraficaalvear/daos/CuentasCorrientesTest.java) provoca ese fallo y comprueba que se revierta toda la operación.

## Galería

<details>
<summary><strong>Servicios</strong> · Consultar precios y trabajos anteriores</summary>

Cada servicio tiene una ficha con su precio sugerido y sus últimas ventas. Al actualizar el catálogo, se conservan los importes de los trabajos ya vendidos.

![Catálogo de seis servicios y ficha de Calcomanías con precio, estimador y última venta](docs/capturas/servicios.png)

</details>

<details>
<summary><strong>Ventas</strong> · Cargar un trabajo con una seña</summary>

El formulario calcula el total y el saldo mientras se carga el pedido. Así se ve la venta de Taller Sur si se ingresa la seña correcta desde el principio.

![Nueva venta de un ploteo de vidriera con un pago parcial de 60.000 pesos](docs/capturas/venta.png)

</details>

<details>
<summary><strong>Historial</strong> · Encontrar ventas con pagos parciales</summary>

La búsqueda por cliente, número o detalle se combina con el estado de pago. Al seleccionar una venta se ven sus servicios, la nota y el saldo.

![Historial filtrado por pago parcial con el detalle de la venta de Taller Sur](docs/capturas/historial.png)

</details>

<details>
<summary><strong>Caja diaria</strong> · Distinguir ventas de cobros y exportar el cierre en PDF</summary>

En este ejemplo, las cinco ventas suman $232.000. Se cobraron $154.000 y quedaron $78.000 pendientes. Si mañana se cobra una cuota, figurará entre los cobros de mañana sin volver a contar la venta.

![Cierre de caja con cinco ventas y acceso a Exportar PDF](docs/capturas/caja.png)

</details>

## Diseño de ventas

Separé la preparación de la venta de su escritura en SQLite. El formulario puede mostrar el cobro antes de confirmar y las pruebas pueden verificar los cálculos sin abrir JavaFX.

| Componente | Responsabilidad |
| --- | --- |
| [CarritoVenta](src/main/java/com/alvear/multigraficaalvear/ventas/CarritoVenta.java) | Agrega servicios y permite revisar una edición antes de aplicarla. |
| [ReglasVenta](src/main/java/com/alvear/multigraficaalvear/ventas/ReglasVenta.java) | Suma los subtotales en centavos y valida la fecha, el total y el cobro. |
| [ServicioVentas](src/main/java/com/alvear/multigraficaalvear/ventas/ServicioVentas.java) | Contrasta los servicios con el catálogo y prepara una copia del pedido para confirmar. |
| [VentaDAO](src/main/java/com/alvear/multigraficaalvear/daos/VentaDAO.java) | Guarda la venta, sus artículos y el pago inicial, si lo hay, dentro de una transacción. |

La interfaz usa JavaFX y FXML. Los datos se guardan en SQLite mediante JDBC y los informes de caja se generan con iText. Las versiones de las dependencias están en [pom.xml](pom.xml).

## Pruebas automáticas en Windows

[![Pruebas en Windows para main](https://github.com/ValentinoL09/CuentasCorrientes_Aplicacion/actions/workflows/pruebas.yml/badge.svg?branch=main&event=push)](https://github.com/ValentinoL09/CuentasCorrientes_Aplicacion/actions/workflows/pruebas.yml)

[GitHub Actions](.github/workflows/pruebas.yml) ejecuta la misma suite de JUnit 5 con Java 17 y 24. Las pruebas usan bases en memoria o temporales. Las pruebas de arquitectura detectan accesos directos a la base desde las pantallas y dependencias de la interfaz en las reglas de negocio.

En la [ejecución de referencia de `06dc3e6`](https://github.com/ValentinoL09/CuentasCorrientes_Aplicacion/actions/runs/53192941395), los dos entornos aprobaron las **344 pruebas**. Entre ellas hay casos de corrección de cobros, cierre por fecha y recuperación de respaldos.

JaCoCo comprueba la cobertura global y la de cada uno de los cinco paquetes de negocio. Consultá los [mínimos y los comandos para reproducir los controles](docs/desarrollo.md#controles-de-calidad).

## Probar y compilar

Con Git y un JDK 17 o 24, abrí PowerShell en una carpeta de desarrollo. La primera compilación requiere Internet. El proyecto incluye Maven Wrapper. Para probar un pull request antes de integrarlo, reemplazá `main` por el nombre de la rama que querés revisar.

```powershell
git clone --branch main --single-branch https://github.com/ValentinoL09/CuentasCorrientes_Aplicacion.git
Set-Location CuentasCorrientes_Aplicacion
.\mvnw.cmd clean package
```

**Ejecutá el JAR desde una carpeta nueva.** La aplicación usa `multigrafica.db` en el directorio de trabajo y puede actualizar una base existente. La [guía de ejecución](docs/desarrollo.md#abrir-la-aplicación) incluye los comandos para crear una carpeta aislada y abrir el programa.

Para recorrer el caso de Taller Sur desde una base vacía, seguí la [guía de uso](docs/uso.md).

## Respaldos y actualizaciones

- **Respaldos.** La limpieza conserva la última automática que superó los controles de archivo y datos, aunque exceda el límite elegido. Se puede enviar otra copia a un pendrive y [revisar el historial antes de recuperar](docs/uso.md#respaldos).
- **Actualizaciones.** La instalación para Windows comprueba la firma y crea un respaldo antes de instalar una nueva versión. Los [archivos de actualización](https://github.com/ValentinoL09/CuentasCorrientes_Aplicacion/releases) requieren una instalación compatible. La [guía de distribución](distribucion/README.md) explica cómo preparar los paquetes.

## Próximas mejoras

- Registrar el medio de pago de cada cobro y mostrar el desglose en caja.
- Unificar la búsqueda por número de cliente y de venta en Clientes y Cuentas corrientes.
- Mostrar el detalle de los cambios en más historiales.

## Autor

[Valentino Lasagno](https://github.com/ValentinoL09) · Estudiante de Ingeniería en Sistemas de Información, UTN.

[Consultas y sugerencias en GitHub](https://github.com/ValentinoL09/CuentasCorrientes_Aplicacion/issues). Usá ejemplos ficticios y evitá adjuntar bases de datos o información de clientes.
