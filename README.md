# Multigráfica Alvear

[![Pruebas en Windows para feat/actualizaciones](https://github.com/ValentinoL09/CuentasCorrientes_Aplicacion/actions/workflows/pruebas.yml/badge.svg?branch=feat%2Factualizaciones&event=push)](https://github.com/ValentinoL09/CuentasCorrientes_Aplicacion/actions/workflows/pruebas.yml)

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

Usá un JDK 17 o 24. Desde la raíz del proyecto ejecutá `.\mvnw.cmd test` en PowerShell o `./mvnw test` en Linux y macOS. La primera ejecución requiere Internet. Maven Wrapper descarga Maven 3.9.16 y verifica su suma SHA-256. No hace falta instalar Maven por separado.

Las pruebas de integración usan bases en memoria o en carpetas temporales, independientes del archivo de trabajo.

Para crear el ejecutable en Windows, usá `.\mvnw.cmd clean package`. Al compilar desde otro sistema para Windows, agregá `-Djavafx.platform=win`. El archivo generado es `target/bd_MultiGraficaAlvear-1.0-SNAPSHOT.jar`.

Para probarlo, copiá el JAR a una carpeta vacía y abrí una terminal en esa carpeta. Ejecutá `java -jar bd_MultiGraficaAlvear-1.0-SNAPSHOT.jar`. Si la carpeta de trabajo carece de `multigrafica.db`, se crea una base nueva. Si existe, el inicio verifica el esquema y puede actualizar las columnas antiguas de clientes y agregar un índice.

Antes de usar datos reales, cerrá todas las instancias y guardá un respaldo independiente. Probá la actualización en una copia de la base. Verificá que corresponda a esta versión del sistema. El código de esta rama no incluye gestión de cheques.

## Pruebas automáticas en Windows

Al subir cambios a una rama o abrir y actualizar un pull request, GitHub Actions compila el proyecto y ejecuta JUnit con Java 17 y 24. Ambos trabajos compilan para Java 17. El indicador de arriba corresponde a los envíos a `feat/actualizaciones`. El flujo compila desde las fuentes con el mismo Maven Wrapper del proyecto. No firma ni publica actualizaciones.

En **Actions → Pruebas en Windows**, elegí una ejecución para ver los resultados por versión de Java. Podés descargar los informes durante 14 días. Descomprimí el archivo y abrí `site/jacoco/index.html` para explorar la cobertura por paquete y clase. Los resultados de JUnit están en `surefire-reports`. Si falla una prueba, el informe de cobertura puede ser parcial.

Para repetir la verificación de GitHub Actions en una copia de desarrollo, ejecutá `.\mvnw.cmd -B -ntp -Pcobertura clean verify` en PowerShell. Abrí `target/site/jacoco/index.html` para consultar el informe. El perfil `cobertura` es opcional y no exige un porcentaje mínimo.

## Archivos de trabajo

Antes de actualizar una copia antigua, cerrá la aplicación y guardá fuera del repositorio la base de datos, los PDF y las preferencias del editor que quieras conservar. Al incorporar la limpieza, Git puede retirar de esa copia los archivos que antes estaban bajo seguimiento.

Mantené las instalaciones, las bases de trabajo, los respaldos y las claves de firma fuera del repositorio. Maven regenera `target` al compilar. Revisá los archivos preparados con `git diff --cached --name-only` antes de compartir un cambio.
