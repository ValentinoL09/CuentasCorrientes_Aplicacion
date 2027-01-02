[Volver al proyecto](../README.md) · [Compilar y abrir el programa](desarrollo.md)

# Guía de uso de Multigráfica Alvear

Para hacer este recorrido, [abrí la aplicación en una carpeta nueva](desarrollo.md#abrir-la-aplicación) y usá datos ficticios. En una base vacía la primera venta será la número 1. En las capturas es la número 5 porque ya había cuatro ventas de ejemplo.

## Registrar una venta

1. En **Clientes → Nuevo cliente**, escribí `Taller Sur` en **Empresa o nombre** y elegí **Guardar cliente**.
2. En **Servicios → Nuevo servicio**, cargá `Ploteo de vidriera`, categoría `Vinilos` y precio sugerido `100000`. Elegí **Guardar servicio**.
3. En **Ventas → Nueva venta**, seleccioná ese cliente y ese servicio. Dejá la cantidad en 1 y presioná **Agregar**.
4. En **Detalles de la venta**, escribí `Vinilo de corte para el frente del local`. En **Monto recibido**, ingresá `60000`. Revisá que el estado sea **Pago parcial** y que el saldo sea **$40.000**.
5. Verificá la fecha y elegí **Finalizar venta → Confirmar venta**.

En **Ventas → Historial de ventas**, buscá `vinilo` y seleccioná **Pago parcial**. El detalle debe mostrar $100.000 vendidos y $60.000 recibidos.

**Para ensayar la corrección** del [caso de uso](../README.md#un-pago-mal-cargado) en la base de prueba, en el paso 4 elegí **Usar total** en lugar de ingresar la seña. Confirmá la venta por $100.000 y seguí el apartado siguiente. Si ya registraste la seña correcta, pasá a [cobrar el saldo](#cobrar-el-saldo).

## Revisar coincidencias al cargar clientes

Al abrir **Clientes → Nuevo cliente** o **Editar ficha**, solo el nombre es obligatorio. El formulario compara lo que escribís con todas las fichas, aunque tengas filtros activos en el directorio. La ficha que estás editando queda fuera de la comparación.

- **Nombre.** El programa compara el nombre completo sin distinguir mayúsculas, tildes o espacios repetidos. Cada cliente conserva su nombre y su número.
- **Teléfono y correo.** Ambos teléfonos se comparan por sus dígitos completos, incluso si el principal de un cliente figura como alternativo en otro. El correo se compara sin distinguir mayúsculas.
- **CUIT.** Si los 11 dígitos ya pertenecen a otro cliente, el botón de guardado queda deshabilitado. Verificá la ficha o corregí el dato. La base vuelve a controlar el CUIT al guardar.

Si aparecen varias coincidencias, desplazate por la lista. **Ver ficha** abre los datos en modo de lectura. Con **Volver al formulario** recuperás lo que estabas escribiendo. Si ya existe el cliente, cancelá el alta y buscá su número en el directorio, por ejemplo `#012`. Si es otra persona que comparte un nombre, teléfono o correo, elegí **Guardar como otro cliente**. Se crea una ficha con su propio número y saldo independiente. Al editar se mantiene **Guardar cambios**.

**Últimos cambios** permite deshacer hasta cinco operaciones de la sesión. Para cada cliente empezá por la más reciente. Las fichas con ventas asociadas quedan protegidas, incluso si todas están saldadas. Podés editar sus datos de contacto sin alterar las ventas ni los pagos.

## Actualizar los precios de servicios

En el catálogo y en **Actualizar precios** podés buscar por número sin escribir el numeral. Por ejemplo, `12`, `012` y `#012` buscan exactamente el servicio 12 dentro de la categoría elegida. Para buscar un nombre o una categoría que contenga cifras, combiná texto y número, como `Vinilo 12`.

En **Servicios**, podés estimar el importe de varias unidades sin registrar una venta. Al pasar a otra ficha, la calculadora vuelve a una unidad. Si entrás en **Actualizar precios** y volvés a la misma ficha, conserva la cantidad.

1. En **Actualizar precios** marcá los servicios que querés ajustar. El filtro cambia lo que ves y mantiene lo que ya marcaste. Los servicios **A cotizar** quedan fuera del ajuste.
2. Elegí **Aumentar** o **Reducir** e ingresá el porcentaje. Usá coma para los decimales. **Revisar cambios** muestra solo los precios que cambiarán después del redondeo.
3. Comprobá el número, la categoría y los dos importes. Si hay un solo cambio, podés confirmarlo o volver. Si hay varios, podés desmarcar filas. **Fuera del filtro** indica que el servicio estaba oculto en el catálogo cuando abriste la revisión.
4. **Solo visibles** quita los marcados que quedaron fuera del filtro. **Incluir todos** vuelve a marcar todos los servicios de esta revisión. Si desmarcás el último, se deshabilita **Aplicar**. **Volver** conserva la selección corregida sin guardar precios.
5. Confirmá la cantidad indicada en **Aplicar**. Los precios nuevos se usan como sugerencia en las próximas ventas. Las ventas anteriores conservan sus importes.

Por ejemplo, si marcaste dos servicios llamados Impresión por $12.500, filtraste por Vinilos y elegiste un aumento del 10 %, **Solo visibles** deja el de Vinilos en $13.750 y el de Lonas en $12.500 al confirmar.

En **Últimos cambios → Ver detalle** podés revisar cada servicio y sus importes. **Deshacer** muestra lo que se va a restaurar antes de confirmar. Se revierte todo el ajuste en una operación, incluidos únicamente los servicios que cambiaste. El historial conserva las últimas cinco operaciones de la sesión. Si volviste a editar un servicio, deshacé primero su cambio más reciente.

## Corregir un pago

1. Abrí **Cuentas corrientes → Todos los clientes**. Si el cliente no tiene deudas, queda fuera del filtro **Con deuda**.
2. Buscá al cliente por nombre o número de venta y seleccioná su ficha. Si la operación está saldada, comprobá que **Incluir saldadas** esté marcado.
3. Seleccioná la venta y buscá el movimiento en **Historial de pagos**. Verificá su número y su fecha. Pulsá **Modificar**.
4. Ingresá el **importe correcto de ese pago**. En el ejemplo corresponde `60000`. Los $40.000 representan lo que falta cobrar. Para los centavos usá coma, por ejemplo `1250,50`.
5. Revisá el total pagado, el saldo de la venta y la deuda del cliente. Elegí **Guardar cambio** o **Cancelar**.

El cambio conserva la fecha, el número del pago y las otras cuotas. También se puede corregir una entrega inicial si tiene su propio movimiento. El importe debe ser positivo y la suma de los pagos no puede superar el total de la venta. Esta opción no permite anular un pago.

Si el saldo o el movimiento cambió en otra sesión, revisá los importes actualizados antes de volver a intentarlo. Cada corrección deja en `auditoria` el importe previo, el nuevo y la fecha y hora del cambio.

**Borradores.** Si escribís un pago y cambiás de venta, el importe y la fecha quedan pendientes mientras seguís en Cuentas corrientes. El botón de borradores permite volver a ellos. Si una corrección salda la venta, al guardarla se descarta solo el borrador de esa venta. Si queda deuda, revisá el importe pendiente antes de confirmarlo. Al cancelar la corrección o fallar el guardado, el borrador se conserva.

**Ventas antiguas.** Si el acumulado supera la suma de movimientos, la diferencia se conserva como entrega inicial sin registro individual. Solo pueden editarse los pagos con un registro propio. Si el historial supera el acumulado de la venta, verificá los comprobantes antes de intervenir en los datos.

## Cobrar el saldo

Cuando el cliente haga una nueva entrega, seleccioná la venta en **Cuentas corrientes**. En **Nuevo pago** elegí la fecha del cobro, ingresá el importe o pulsá **Usar saldo**, y seleccioná **Registrar pago → Confirmar pago**.

![Cuenta de Taller Sur con el primer pago de 60.000 pesos y un saldo de 40.000 por cobrar](capturas/cuentas.png)

Al cobrar los $40.000 restantes, el historial debe mostrar dos pagos por $60.000 y $40.000. La venta queda saldada y se puede consultar en **Todos los clientes**.

## Interpretar el cierre

En **Caja diaria**, elegí el período. El cálculo incluye las dos fechas seleccionadas. **Esta semana** abarca desde el lunes hasta hoy y **Este mes** desde el primer día del mes hasta hoy.

**Buscar movimientos.** Usá `1`, `#1` o `# 1` para ver los movimientos de la venta #1 dentro del período. Si tiene varios pagos en días distintos, pueden aparecer varias filas de la misma venta. Para buscar cifras dentro de un nombre o detalle, incluí una palabra, por ejemplo `Ruta 1` o `Calendarios 2027`. Podés combinar la búsqueda con los filtros de movimientos. Al cambiar de período se limpian los filtros.

| Indicador | Qué suma |
| --- | --- |
| Total vendido | Las ventas registradas en el período, aunque sigan impagas. |
| Pendiente al cierre | Lo que quedaba por cobrar al final del período por esas ventas. Los pagos posteriores quedan fuera del cálculo. |
| Total cobrado | Los pagos del período, incluidos los de ventas anteriores. |

Si la venta se realiza el lunes y se termina de cobrar el martes, el cierre cambia según las fechas elegidas.

| Período | Vendido | Pendiente al cierre | Cobrado |
| --- | ---: | ---: | ---: |
| Lunes | $100.000 | $40.000 | $60.000 |
| Martes | $0 | $0 | $40.000 |
| Lunes y martes | $100.000 | $0 | $100.000 |

El martes se cobra una deuda del lunes. La columna de pendientes del martes solo considera las ventas del martes.

**Exportar PDF** permite elegir el nombre y la carpeta. El informe abarca el período completo. Si filtrás la tabla, el pie muestra lo cobrado en las filas visibles. Al corregir un pago, el cambio se aplica a la fecha del movimiento original. Volvé a exportar los informes afectados.

## Respaldos

Desde el menú principal, entrá en **Respaldar datos**.

- **Respaldar ahora** guarda una copia manual en la ubicación que elijas.
- **Configurar** permite elegir la frecuencia, la carpeta local y cuántas copias automáticas conservar. Si activás **Guardar también en un pendrive** y lo retirás, el envío externo queda pendiente. Volvé a conectar el mismo dispositivo y revisá el estado en el historial.
- **Abrir copia** incorpora una copia externa al historial. **Verificar copia** comprueba el archivo seleccionado sin reemplazar los datos de trabajo.
- **Revisar recuperación** compara los recuentos de clientes, ventas, pagos y servicios. Para inspeccionar los datos sin restaurarlos, elegí **Cancelar**.

El historial distingue la integridad del archivo de la posibilidad de recuperar los datos. **Sin revisar** indica que falta evaluar los datos en esta sesión. Seleccioná **Verificar copia** para actualizar el diagnóstico. Si aparece **Bloqueada**, leé el motivo en la ficha y conservá el archivo. Por ejemplo, una cantidad nula, fraccionaria, fuera de rango o menor que uno bloquea la recuperación. La validación se repite antes de reemplazar los datos.

**Con advertencias** indica que una o más ventas carecen de artículos. El sistema conserva los importes originales y no puede reconstruir esos totales. Comparalos con los comprobantes. Si decidís continuar, marcá la casilla de revisión y escribí `RECUPERAR`. Si tenés dudas, cancelá. Una automática con advertencias no reemplaza a la última protegida.

En ventas con artículos se compara el total con los precios guardados al vender, aunque haya cambiado el catálogo. Se admite redondear al centavo por unidad, por renglón o al final de la venta. Si ningún cálculo coincide o si falta una referencia obligatoria, la recuperación queda bloqueada. Un cliente o tipo de venta sin asignar se admite cuando el campo es nulo. Un identificador cargado debe existir.

**Protegida** identifica la automática más reciente que pasó ambos controles. Si queda fuera de las 7, 15 o 30 automáticas locales que se conservan, se guarda además del límite. Si ninguna pasa los controles, la limpieza se suspende. Revisá el espacio disponible y los datos de origen. Las manuales y los envíos pendientes siguen fuera de la limpieza.

**Cómo leer el historial.** Si elegiste guardar siete automáticas y las siete últimas están bloqueadas, podés ver una octava con el sello **Protegida**. Antes de recuperar, compará la fecha y los recuentos con lo que esperás encontrar. Para salir de la vista previa sin cambios, elegí **Cancelar**.

Que una copia figure como **Apta** indica que superó los controles disponibles. Antes de depender de una copia antigua, ensayá la recuperación en otra instalación aislada y compará los artículos, los importes y los pagos con tus comprobantes.

**Confirmar una recuperación reemplaza los datos actuales.** Los movimientos posteriores a la copia dejarán de aparecer. El sistema guarda una copia **Antes de recuperar**. Antes de una recuperación real, conservá además un respaldo independiente y cerrá otras instancias del programa.

## Actualizaciones para Windows

En una instalación empaquetada, el panel **Actualizaciones** permite consultar una versión, posponerla o instalarla. Si hay formularios pendientes, volvé a completarlos antes de reiniciar. **Actualizar resumen** vuelve a consultar las ventas y las deudas del menú.

Antes de instalar, reservá espacio para el programa y dos copias de la base. La versión que descarga la actualización hace la primera. Al arrancar por primera vez, la versión nueva hace otra antes de adaptar la base. Ambas quedan en `respaldos` con la versión de origen. Los arranques normales no repiten este paso.

Si aparece **No se pudo verificar el respaldo**, elegí **Ver detalles**. Si el mensaje menciona una venta o un pago, anotá el número y revisá el movimiento con los comprobantes. Si indica un problema de acceso, revisá el espacio y los permisos de la carpeta. Conservá las copias existentes. Si el aviso aparece al reiniciar, aceptalo para volver a la versión anterior. El programa no restaura la base automáticamente.

La demo por Internet usa un canal de prueba independiente y crea datos ficticios en la PC. Si recibiste el ZIP de esa demo, extraelo en una carpeta nueva, consultá `LEEME.txt` y abrí `Iniciar.cmd`. La [guía de distribución](../distribucion/README.md) explica las diferencias entre la demo y el canal estable.
