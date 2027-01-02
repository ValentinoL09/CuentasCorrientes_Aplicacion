[Volver al proyecto](../README.md) · [Guía de uso](uso.md) · [Distribución para Windows](../distribucion/README.md)

# Compilación y pruebas

La aplicación está pensada para una PC con Windows y una base SQLite local. Las capturas muestran datos ficticios. Una compilación desde las fuentes arranca sin esos ejemplos. Esta versión no incluye gestión de cheques.

## Preparar el entorno

Usá Git y un JDK 17 o 24. La primera ejecución requiere Internet para descargar Maven y las dependencias. El [Wrapper](../.mvn/wrapper/maven-wrapper.properties) usa Maven 3.9.16 y verifica el SHA-256 de la distribución. No hace falta instalar Maven por separado.

Para una copia nueva de `main`, abrí PowerShell en una carpeta de desarrollo. Si querés evaluar un pull request, reemplazá `main` por la rama de origen en el comando de clonación.

```powershell
git clone --branch main --single-branch https://github.com/ValentinoL09/CuentasCorrientes_Aplicacion.git
Set-Location CuentasCorrientes_Aplicacion
java -version
.\mvnw.cmd --version
```

Si ya tenés el proyecto, trabajá desde la raíz que contiene `pom.xml` y `mvnw.cmd`. Antes de actualizar un clon antiguo, leé [Archivos de trabajo](#archivos-de-trabajo).

## Compilar

En Windows, este comando ejecuta las pruebas y empaqueta las dependencias en el JAR.

```powershell
.\mvnw.cmd clean package
```

Comprobá que aparezca `BUILD SUCCESS` y que exista `target/bd_MultiGraficaAlvear-1.0-SNAPSHOT.jar`. El nombre del JAR de desarrollo proviene de [pom.xml](../pom.xml). Las versiones que distribuye el actualizador tienen su propia numeración.

Para generar el JAR de Windows desde Linux o macOS, usá `./mvnw -Djavafx.platform=win clean package`.

## Abrir la aplicación

**La ubicación de la base depende del directorio desde el que se ejecuta Java.** Al iniciar en desarrollo, la aplicación puede crear `multigrafica.db` si falta. Una instalación con canal de actualizaciones requiere una base existente. Si encuentra una base existente, puede actualizar columnas de clientes o agregar un índice. Mantené los datos del negocio fuera del entorno de desarrollo.

Después de compilar, ejecutá este bloque en PowerShell desde la raíz del proyecto. Crea una carpeta de prueba nueva dentro del directorio temporal de Windows y vuelve al directorio original cuando cerrás la aplicación.

```powershell
$jar = Get-Item -LiteralPath '.\target\bd_MultiGraficaAlvear-1.0-SNAPSHOT.jar' -ErrorAction Stop
$destino = Join-Path $env:TEMP ("Multigrafica-" + [guid]::NewGuid().ToString('N'))
$prueba = New-Item -ItemType Directory -Path $destino -ErrorAction Stop
Copy-Item -LiteralPath $jar.FullName -Destination $prueba.FullName -ErrorAction Stop
Write-Output $prueba.FullName
Push-Location -LiteralPath $prueba.FullName -ErrorAction Stop
try {
    java -jar $jar.Name
}
finally {
    Pop-Location
}
```

La carpeta es temporal. Para conservar la prueba entre sesiones, anotá la ruta que muestra PowerShell y volvé a abrir el JAR desde esa carpeta antes de que Windows la limpie. Cada repetición del bloque crea otra carpeta vacía.

Seguí el [ejemplo del ploteo de vidriera](uso.md#registrar-una-venta) para registrar una seña y verificar el saldo. La compilación de desarrollo funciona sin el canal de actualizaciones de la instalación empaquetada.

## Pruebas y cobertura

Para ejecutar únicamente las pruebas, usá `.\mvnw.cmd test` en PowerShell o `./mvnw test` en Linux y macOS. Las pruebas de integración usan bases en memoria o en carpetas temporales.

Para reproducir la verificación de [GitHub Actions](../.github/workflows/pruebas.yml) con el JDK activo, ejecutá lo siguiente.

```powershell
.\mvnw.cmd -B -ntp -Pcobertura clean verify
```

Abrí `target/site/jacoco/index.html` para consultar la cobertura por paquete y clase. Los resultados individuales de JUnit quedan en `target/surefire-reports`. El perfil `cobertura` genera el informe y comprueba los mínimos en la fase `verify`. GitHub Actions ejecuta ese mismo comando en cada JDK.

### Controles de calidad

| Alcance de JaCoCo | Mínimo de líneas | Mínimo de ramas |
| --- | ---: | ---: |
| Proyecto completo | 78 % | 65 % |
| Cada paquete de negocio (`ventas`, `pagos`, `caja`, `clientes` y `servicios`) | 95 % | 90 % |

Los mínimos del [perfil de Maven](../pom.xml) se aplican al total y a cada uno de los cinco paquetes por separado. Una buena cobertura de ventas no compensa una caída en pagos. Los límites dejan margen frente a pequeñas diferencias entre entornos. Si la cobertura sube de forma sostenida, revisá los mínimos con los resultados de ambos JDK.

- **Mientras desarrollás**, ejecutá una prueba puntual con `.\mvnw.cmd "-Dtest=ServicioVentasTest" test`. Para revisar la arquitectura, usá `.\mvnw.cmd "-Dtest=ArquitecturaTest" test`. La fase `test` permite trabajar por partes sin evaluar los porcentajes del proyecto entero.
- **Antes de subir cambios**, ejecutá la verificación completa con `-Pcobertura clean verify`, sin filtrar pruebas. Si aparece `Rule violated`, buscá el paquete y el contador indicados en el informe. Revisá qué comportamiento quedó sin probar y agregá un caso que lo compruebe. Un informe parcial no representa a la suite completa.

[ArquitecturaTest](../src/test/java/com/alvear/multigraficaalvear/arquitectura/ArquitecturaTest.java) usa ASM con alcance de prueba para leer las referencias directas de las clases compiladas, incluidas las internas. Si encuentra una infracción, muestra la clase de origen y el tipo que utiliza.

| Origen | Dependencias que detecta la prueba |
| --- | --- |
| Paquetes de negocio | Interfaz gráfica, controladores, DAO, configuración y acceso directo a la base. |
| Controladores | DAO, configuración y acceso directo a la base. |
| DAO y configuración | Interfaz gráfica y controladores. |
| Modelos | Interfaz gráfica, controladores, persistencia y paquetes de negocio. |

Los contratos actuales pueden propagar `SQLException`. La prueba permite esa excepción y comprueba los demás tipos de JDBC. Por ejemplo, si un controlador pasa a usar `VentaDAO`, revisá el contrato del servicio e inyectá la implementación desde la fábrica. El análisis cubre referencias de tipos en el código compilado. Las dependencias cargadas por nombre mediante reflexión o FXML requieren pruebas de ejecución.

### Qué verifican las pruebas

| Prueba | Caso que cubre |
| --- | --- |
| [ServicioVentasTest](../src/test/java/com/alvear/multigraficaalvear/ventas/ServicioVentasTest.java) | Preparar un pedido y validar el catálogo antes de guardarlo. |
| [RegistroVentaTest](../src/test/java/com/alvear/multigraficaalvear/daos/RegistroVentaTest.java) | Registrar la venta, sus artículos y la entrega inicial. |
| [CuentasCorrientesTest](../src/test/java/com/alvear/multigraficaalvear/daos/CuentasCorrientesTest.java) | Corregir un pago, conservar las demás cuotas y revertir la operación si falla la auditoría. |
| [CajaDiariaTest](../src/test/java/com/alvear/multigraficaalvear/daos/CajaDiariaTest.java) | Separar los cobros del período de las ventas de días anteriores. |
| [GestorRespaldosTest](../src/test/java/com/alvear/multigraficaalvear/respaldos/GestorRespaldosTest.java) | Comprobar los datos de una copia antes de recuperar. |
| [DatabaseConnectionTest](../src/test/java/com/alvear/multigraficaalvear/config/DatabaseConnectionTest.java) | Reabrir la base entre operaciones y detenerse si falta el archivo o una tabla. |
| [TransaccionTest](../src/test/java/com/alvear/multigraficaalvear/config/TransaccionTest.java) | Simular la pérdida de respuesta después del commit de una venta y de un pago. |
| [AccesoDatosTest](../src/test/java/com/alvear/multigraficaalvear/daos/AccesoDatosTest.java) | Contrastar ventas, abonos y correcciones con los saldos y la caja después de reconectar. |
| [MenuPrincipalTest](../src/test/java/com/alvear/multigraficaalvear/interfaz/MenuPrincipalTest.java) | Verificar importes, estados, navegación, borradores y recuperación del resumen en JavaFX. |
| [FlujoCobrosTest](../src/test/java/com/alvear/multigraficaalvear/interfaz/FlujoCobrosTest.java) | Comprobar una venta con seña, abonos, correcciones, cancelaciones y cierres de distintos días. |
| [CatalogosTest](../src/test/java/com/alvear/multigraficaalvear/interfaz/CatalogosTest.java) | Comprobar homónimos, CUIT, cuentas, íconos, cambios de precio y operaciones de deshacer. |
| [RespaldosFXTest](../src/test/java/com/alvear/multigraficaalvear/controllers/RespaldosFXTest.java) | Configurar la retención, cancelar una recuperación y volver al estado previo en una base temporal. |
| [ActualizacionesFXTest](../src/test/java/com/alvear/multigraficaalvear/controllers/ActualizacionesFXTest.java) | Probar el panel con publicaciones locales, borradores y paquetes que no coinciden con su ficha. |

### Pruebas del menú principal

Para ejecutar solo estos recorridos desde PowerShell, usá `.\mvnw.cmd "-Dtest=MenuPrincipalTest" test`. La primera ejecución puede descargar Monocle. Es una dependencia de prueba. Surefire usa una pantalla virtual y renderizado por software únicamente en la JVM de pruebas. La aplicación conserva su configuración gráfica habitual.

[EntornoFX](../src/test/java/com/alvear/multigraficaalvear/interfaz/EntornoFX.java) inicia JavaFX una vez por suite y ejecuta cada método `@Test` en el hilo de la interfaz. El límite de 30 segundos por método permite detectar bloqueos. Para nuevos casos sincrónicos, usá `@ExtendWith(EntornoFX.class)` y manipulá los controles dentro del método de prueba. Si una operación es asíncrona, coordiná la prueba con su finalización sin bloquear el hilo gráfico.

Cada caso carga el FXML y la fábrica de controladores con una base SQLite temporal propia. El recorrido excluye el arranque de respaldos, el actualizador y el archivo de trabajo del negocio. La prueba de recuperación provoca deliberadamente el mensaje «Fallo de lectura simulado por MenuPrincipalTest». Verificá el resultado en Surefire. Estos recorridos comprueban los controles y sus datos. La apariencia, el foco del teclado y el escalado de Windows siguen requiriendo revisión manual.

### Recorridos de ventas, cuentas y caja

Desde PowerShell, ejecutá `.\mvnw.cmd "-Dtest=MenuPrincipalTest,FlujoCobrosTest" test` para probar las tres pantallas junto con el menú. [Menu](../src/test/java/com/alvear/multigraficaalvear/interfaz/Menu.java) carga las vistas y [DialogosFX](../src/test/java/com/alvear/multigraficaalvear/interfaz/DialogosFX.java) responde a los diálogos al abrirse. La ventana de cada caso de cobros se cierra al terminar, incluso si falla una comprobación.

El recorrido principal registra $100.000,50 con una seña de $25.000,50, agrega $30.000 y corrige ese abono a $20.000. Deben quedar dos pagos, $45.000,50 cobrados y $55.000 pendientes. Otro caso verifica que un abono de hoy sobre una venta de ayer figure en la caja de hoy y conserve el saldo que había al cierre de ayer.

Dos casos instalan disparadores SQLite temporales para interrumpir el registro del anticipo o la auditoría de una corrección. Los mensajes «Fallo simulado de anticipo» y «Fallo simulado de auditoría» son deliberados. Verificá en Surefire que los casos aprueben y que se hayan revertido los cambios correspondientes.

### Catálogos, respaldos y actualizaciones

Para ejecutar los cinco grupos de pruebas de interfaz, usá este comando en PowerShell.

```powershell
.\mvnw.cmd "-Dtest=MenuPrincipalTest,FlujoCobrosTest,CatalogosTest,RespaldosFXTest,ActualizacionesFXTest" test
```

- **Clientes y Servicios.** El menú abre las vistas reales sobre SQLite temporal. Hay dos clientes llamados Taller Sur con deudas distintas y dos servicios llamados Impresión a $12.500. Al aplicar un 10 % solo a los visibles de Vinilos, el servicio #012 debe pasar a $13.750, el #027 debe quedar en $12.500 y la venta anterior debe conservar sus $10.000.
- **Respaldos.** La prueba de la pantalla carga el FXML y comprueba que una automática bloqueada muestre el motivo y que la protegida permita revisar la recuperación. Los diálogos se prueban con un gestor en un directorio temporal. La recuperación se confirma escribiendo `RECUPERAR`. El caso verifica también la copia previa y la usa para volver atrás. Los selectores nativos de carpetas y la agenda automática del programa quedan fuera de estos recorridos.
- **Actualizaciones.** El panel usa el canal local `demo` y [FichaDemo](../src/test/java/com/alvear/multigraficaalvear/actualizacion/FichaDemo.java) con claves efímeras. Se comprueban el rechazo de una ficha alterada, el reintento, la postergación, el bloqueo por borradores y el rechazo de un paquete modificado. La prueba espera el control de resultado mientras JavaFX procesa eventos. No se consulta Internet ni se ejecuta un instalador.

Los casos de respaldos y actualizaciones montan cada componente por separado. Para probarlos, evitá iniciar `MainApp` o el coordinador automático de respaldos, que toma el directorio de trabajo como raíz. La instalación completa y el reinicio se validan por separado en una PC de prueba.

### Conexión y transacciones

[MainApp](../src/main/java/com/alvear/multigraficaalvear/MainApp.java) abre una sesión para las operaciones secuenciales del hilo de JavaFX y la cierra al salir. [FabricaControladores](../src/main/java/com/alvear/multigraficaalvear/FabricaControladores.java) inyecta las dependencias de las vistas, incluidas las que el menú carga después del inicio. El menú conserva los formularios y sus borradores. Las tareas de respaldo y actualización mantienen sus propias conexiones.

Cada repositorio solicita la conexión al comenzar una operación. Si está cerrada, [DatabaseConnection](../src/main/java/com/alvear/multigraficaalvear/config/DatabaseConnection.java) vuelve a abrir el archivo existente con claves foráneas activas y comprueba las tablas principales sin ejecutar migraciones. Cuando el sistema de archivos proporciona un identificador, también comprueba que siga siendo el mismo archivo. Evitá mover o reemplazar la base con la aplicación abierta.

[Transaccion](../src/main/java/com/alvear/multigraficaalvear/config/Transaccion.java) mantiene en una sola conexión la venta, los artículos y el anticipo. Lo mismo se aplica al pago y su saldo. Si falla un paso, intenta revertir el conjunto. Si se pierde la confirmación o falla la reversión, descarta la conexión y comunica la incertidumbre. El programa nunca repite la escritura por su cuenta. Antes de volver a intentarlo, consultá el historial y el saldo. Si la confirmación llegó y solo falló la limpieza de la conexión, el cambio queda confirmado.

### Gestión de clientes

[ServicioClientes](../src/main/java/com/alvear/multigraficaalvear/clientes/ServicioClientes.java) recibe un repositorio y coordina las consultas, el guardado y el historial de la sesión. [ConsultaClientes](../src/main/java/com/alvear/multigraficaalvear/clientes/ConsultaClientes.java) conserva los criterios de orden, filtro y selección al volver de la cuenta. El listado y las cuentas comparten el cálculo de deuda en centavos de [CuentaCliente](../src/main/java/com/alvear/multigraficaalvear/models/CuentaCliente.java).

[DetectorDuplicados](../src/main/java/com/alvear/multigraficaalvear/clientes/DetectorDuplicados.java) construye un índice al abrir el formulario. Las coincidencias se calculan en memoria. [ReglasCliente](../src/main/java/com/alvear/multigraficaalvear/clientes/ReglasCliente.java) valida la propuesta antes de guardarla. Dentro de la transacción, [ClienteDAO](../src/main/java/com/alvear/multigraficaalvear/daos/ClienteDAO.java) comprueba el estado de la ficha y los conflictos de CUIT al agregarlo o cambiarlo. El historial solo se modifica si la operación termina correctamente.

Para probar el flujo usá dos fichas llamadas Taller Sur con distintos encargados. Filtrá por el número de una de ellas y abrí **Nuevo cliente**. Escribí el mismo nombre con dos espacios. Comprobá que aparezcan las dos fichas, que puedas consultarlas sin perder el formulario y que un CUIT repetido impida guardar. [ProteccionClientesTest](../src/test/java/com/alvear/multigraficaalvear/controllers/ProteccionClientesTest.java) verifica el aislamiento de saldos y la reversión de cambios con SQLite en memoria.

### Gestión de servicios

[ConsultaServicios](../src/main/java/com/alvear/multigraficaalvear/servicios/ConsultaServicios.java) aplica los filtros y el orden. [SeleccionServicios](../src/main/java/com/alvear/multigraficaalvear/servicios/SeleccionServicios.java) conserva las marcas por número de servicio al cambiar de filtro. [CalculadoraServicio](../src/main/java/com/alvear/multigraficaalvear/servicios/CalculadoraServicio.java) toma como referencia la última ficha mostrada en el catálogo.

[AjustePrecios](../src/main/java/com/alvear/multigraficaalvear/servicios/AjustePrecios.java) calcula en centavos y redondea una vez por precio. [RevisionPrecios](../src/main/java/com/alvear/multigraficaalvear/servicios/RevisionPrecios.java) recibe los cambios efectivos y una copia de los identificadores visibles. Las casillas se muestran si la propuesta original contiene varios cambios, incluso si se deja uno solo marcado.

[CatalogoServicios](../src/main/java/com/alvear/multigraficaalvear/servicios/CatalogoServicios.java) registra en memoria los cambios confirmados por [RepositorioServicios](../src/main/java/com/alvear/multigraficaalvear/servicios/RepositorioServicios.java). [ServicioDAO](../src/main/java/com/alvear/multigraficaalvear/daos/ServicioDAO.java) verifica los datos anteriores de cada fila incluida dentro de la transacción, tanto al guardar como al deshacer. Si falla una fila se revierte el conjunto y se conserva el historial.

[RevisionPreciosTest](../src/test/java/com/alvear/multigraficaalvear/servicios/RevisionPreciosTest.java) prueba homónimos, filtros y selecciones parciales. [CatalogoServiciosTest](../src/test/java/com/alvear/multigraficaalvear/servicios/CatalogoServiciosTest.java) verifica los cambios con SQLite en memoria. Para revisar JavaFX, seguí el [ejemplo de dos impresiones](uso.md#actualizar-los-precios-de-servicios). Probá también dejar vacío el porcentaje después de elegir 15 %. Debe desaparecer el resaltado y quedar deshabilitada la revisión.

### Cómo se calcula la caja

[ServicioCaja](../src/main/java/com/alvear/multigraficaalvear/caja/ServicioCaja.java) valida el período y solicita una lectura de las ventas y sus pagos. [CalculadoraCierre](../src/main/java/com/alvear/multigraficaalvear/caja/CalculadoraCierre.java) reconstruye el saldo en centavos hasta la fecha elegida. Necesita el historial completo para distinguir un anticipo antiguo de un pago posterior al cierre.

[FiltroMovimientos](../src/main/java/com/alvear/multigraficaalvear/caja/FiltroMovimientos.java) calcula las filas visibles y su subtotal. Las tarjetas y el PDF usan el cierre completo. [CierrePeriodoTest](../src/test/java/com/alvear/multigraficaalvear/daos/CierrePeriodoTest.java) comprueba el recorrido con SQLite en memoria y un PDF temporal.

### Comprobar la retención de respaldos

Para repetir solo las pruebas del gestor y de la pantalla desde PowerShell, ejecutá `.\mvnw.cmd "-Dtest=GestorRespaldosTest,RespaldosFXTest" test`.

La rotación se prueba con límites de 7, 15 y 30. Una copia apta queda detrás de varias con pagos incoherentes. Tras reiniciar el gestor, la prueba recupera la copia protegida, compara el importe y genera otra automática sana para comprobar que vuelve a regir el límite. Otro caso comprueba que la limpieza se suspenda cuando ninguna automática supera la revisión.

La prueba de cantidades inválidas controla dos momentos, la vista previa y la aplicación sobre una copia temporal. Comprueba que el rechazo deje intactos tanto el archivo de origen como la base activa.

### Resultados en Windows

El flujo se ejecuta al subir cambios a una rama y al abrir o actualizar un pull request. Los dos entornos compilan para Java 17 con el Wrapper del proyecto. Este flujo se limita a las pruebas y a los informes. La insignia del README corresponde a los envíos a `main`.

En la [ejecución de referencia de `06dc3e6`](https://github.com/ValentinoL09/CuentasCorrientes_Aplicacion/actions/runs/53192941395) pasaron 344 pruebas con cada JDK, sin fallos, errores ni omisiones. El total incluye las cinco pruebas de arquitectura, 81 de `GestorRespaldosTest` y cinco de `RespaldosFXTest`. Para validar el diseño y el escalado en una pantalla física, complementá la suite con el [recorrido de la interfaz](uso.md).

En [Actions → Pruebas en Windows](https://github.com/ValentinoL09/CuentasCorrientes_Aplicacion/actions/workflows/pruebas.yml), elegí una ejecución y el informe del JDK que te interesa. Los archivos se conservan durante 14 días. Descomprimí el ZIP y abrí `site/jacoco/index.html`. Los XML están en `surefire-reports`. Si falla una prueba, la cobertura puede ser parcial.

## Archivos de trabajo

- Antes de actualizar una copia anterior a la limpieza del repositorio, cerrá la aplicación y guardá fuera del clon la base, los PDF y las preferencias del editor que quieras conservar. Al incorporar la limpieza, Git puede retirar archivos que antes estaban bajo seguimiento.
- Antes de usar datos reales, cerrá todas las instancias, guardá un respaldo independiente y probá la versión con una copia de la base. Verificá que el esquema y los saldos sean los esperados.
- Conservá instalaciones, bases, copias de respaldo y claves privadas fuera del repositorio. Maven regenera `target` al compilar. Revisá `git diff --cached --name-only` antes de compartir cambios.
- Los adjuntos de una versión estable requieren una instalación compatible. Para preparar una instalación, firmar una actualización o probar el canal de Internet, consultá la [guía de distribución](../distribucion/README.md).
