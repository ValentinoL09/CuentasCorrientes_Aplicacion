# Multigráfica Alvear

Aplicación de escritorio en Java 17, JavaFX y SQLite para registrar servicios, clientes, ventas, pagos y cierres de caja.

## Actualizaciones para Windows

La instalación empaquetada incorpora un panel lateral de **Actualizaciones**. Desde el menú se puede revisar una versión nueva, posponerla o instalarla. Si hay formularios pendientes, el panel permite volver a completarlos antes de reiniciar. **Actualizar resumen** solo vuelve a consultar ventas y deudas.

La demo por Internet usa datos ficticios que se crean en la PC y una publicación de prueba independiente de la versión estable. Extraé el ZIP de Windows en una carpeta nueva, abrí `Iniciar.cmd` y consultá `LEEME.txt`. La [guía de distribución](distribucion/README.md) explica cómo compilar, firmar y validar los paquetes.

## Corregir un pago

1. Abrí **Cuentas corrientes**. Si la venta quedó pagada por completo, activá **Incluir ventas saldadas**.
2. Buscá al cliente por nombre o por número de venta. Seleccioná la venta y después el pago que querés corregir. Verificá el número y la fecha del pago.
3. Presioná **Modificar pago**. Escribí el importe correcto de ese pago. Usá coma para los centavos.
4. Revisá el total pagado y el saldo pendiente. Elegí **Guardar cambio** o **Cancelar**.

Por ejemplo, si una venta de $100.000 figura saldada por un único pago y el cliente entregó $60.000, ingresá 60.000. La venta volverá a pendientes con un saldo de $40.000.

Se puede modificar cualquier importe positivo del historial, incluida la entrega inicial registrada. El cambio conserva la fecha y el número del pago. Las otras cuotas quedan intactas. El sistema rechaza importes que superen el total de la venta al sumarlos a los demás pagos. La anulación completa de un pago queda fuera de esta función.

Si el saldo o el pago seleccionado cambió en otra sesión, revisá los valores actualizados antes de volver a intentar la operación. La tabla SQLite `auditoria` guarda el importe previo, el nuevo y la fecha y hora de la corrección. La aplicación guarda el movimiento, el acumulado de la venta y el registro de la corrección en una única transacción.

## Interpretar el cierre

- **Ventas del período** suma los trabajos vendidos entre ambas fechas, inclusive.
- **Pendiente al cierre** muestra cuánto faltaba cobrar al final del período por las ventas de ese período. Los pagos posteriores quedan fuera de ese cálculo.
- **Cobrado en el período** acumula los pagos según su fecha, incluso de ventas anteriores. La corrección afecta el día del pago original. Volvé a exportar los PDF que corresponda actualizar.

Para ventas antiguas, una diferencia positiva entre el total recibido y el historial se conserva como entrega inicial sin movimiento individual. Solo los pagos con registro propio se pueden editar. Si el historial supera el acumulado de la venta, verificá los comprobantes antes de intervenir en los datos.

## Probar y compilar

Usá un JDK 17 o posterior y Maven 3.9. Desde el directorio del proyecto ejecutá las pruebas con `mvn test`. Las pruebas de integración usan bases en memoria o en carpetas temporales, independientes del archivo de trabajo.

Para crear el ejecutable en Windows, usá `mvn clean package`. Al compilar desde otro sistema para Windows, agregá `-Djavafx.platform=win`. El archivo generado es `target/bd_MultiGraficaAlvear-1.0-SNAPSHOT.jar`.

Para probarlo, copiá el JAR a una carpeta vacía y abrí una terminal en esa carpeta. Ejecutá `java -jar bd_MultiGraficaAlvear-1.0-SNAPSHOT.jar`. Si la carpeta de trabajo carece de `multigrafica.db`, se crea una base nueva. Si existe, el inicio verifica el esquema y puede actualizar las columnas antiguas de clientes y agregar un índice.

Antes de usar datos reales, cerrá todas las instancias y guardá un respaldo independiente. Probá la actualización en una copia de la base. Verificá que corresponda a esta versión del sistema. El código de esta rama no incluye gestión de cheques.

## Archivos de trabajo

Mantené las bases, los respaldos y los reportes fuera del repositorio. El archivo `.gitignore` permite excluir archivos nuevos. Los archivos que ya están bajo seguimiento y las versiones anteriores permanecen en Git. Antes de compartir cambios, revisá los archivos preparados con `git diff --cached --name-only`.
