# Distribución de Multigráfica para Windows

La aplicación se instala en una carpeta de escritura local. El archivo Iniciar.cmd ejecuta Multigrafica.jar, que comprueba la firma de la ficha y el contenido del programa antes de abrir la versión elegida. El proceso del menú usa esa misma carpeta de trabajo. La base multigrafica.db y las copias de respaldos quedan fuera de los paquetes de actualización.

## Prueba local aislada

Usá un JDK 17 o posterior en Windows x64. Desde la raíz del proyecto, compilá con Maven y usá un directorio de salida nuevo fuera del repositorio. Ejemplo para PowerShell con dos compilaciones de prueba de la misma aplicación.

```powershell
mvn clean package
$jar = "target/bd_MultiGraficaAlvear-1.0-SNAPSHOT.jar"
java -cp target/classes distribucion/Empaquetar.java demo $jar $jar ..\DemoLocal
```

El comando genera una clave temporal y firma las versiones 1.0.0 y 1.0.1 para esta prueba. Solo incluye la clave pública. Para probar con dos compilaciones diferentes, indicá los dos JAR de Windows en ese orden. Colocá una copia de la base ficticia en la carpeta de la demo y abrí Iniciar.cmd. La demo solo lee la subcarpeta prueba. Una compilación desde el IDE sin configuración de distribución no descarga actualizaciones.

## Canal estable

Para la primera instalación y las publicaciones posteriores se usa el mismo certificado Ed25519 del titular, con su clave privada en un almacén PKCS12 fuera del repositorio. La herramienta solicita la contraseña en una consola interactiva. El titular conserva una copia de recuperación del almacén. Una pérdida o un cambio de clave requerirá planificar cómo instalar la nueva clave pública.

Prepará un archivo de notas UTF-8 con entre uno y tres cambios. Cada título admite hasta 55 caracteres y cada detalle hasta 145.

```properties
titulo.1=Historial de ventas
detalle.1=Buscá una venta por cliente o fecha.
```

Ejemplo con variables de PowerShell que indican la ruta del JAR de Windows, la versión, el archivo de notas, un directorio nuevo fuera del repositorio, la ubicación del almacén y el alias del certificado.

```powershell
java -cp target/classes distribucion/Empaquetar.java estable $jar $version $notas $destino $almacen $alias
```

- Para instalar por primera vez, probá el paquete en una carpeta separada con datos ficticios. La instalación requiere Iniciar.cmd, Multigrafica.jar, la carpeta programa y la base local existente. El iniciador se detiene si la base falta o está vacía. Conservá la instalación anterior y un respaldo verificado al preparar la transición.
- Para actualizar, solo se distribuyen los dos archivos generados en publicar. El tag para la versión 1.2.3 es v1.2.3. Los adjuntos se llaman actualizacion.mg y Multigrafica-1.2.3.jar. Revisá la versión y probala antes de marcarla como última publicación estable en ValentinoL09/CuentasCorrientes_Aplicacion. No publiques bases, respaldos ni claves privadas.
- El botón consulta la ficha de la última publicación estable. Se valida la firma y se comprueban el producto, el canal, el esquema y la versión. Solo después de la confirmación se descarga el JAR de la versión indicada. El programa verifica el tamaño y el hash firmados y crea un respaldo SQLite con comprobación de integridad.
- El iniciador conserva el JAR anterior. El nuevo proceso confirma la versión con un cambio atómico de la ficha activa cuando abre la ventana y puede leer el resumen. Si termina antes de confirmar, se vuelve a abrir la versión anterior. El programa nunca restaura una copia de la base automáticamente.
- Esta primera versión del actualizador admite únicamente cambios compatibles con el esquema 1 y el iniciador existente. Un cambio de esquema incompatible o del propio iniciador requiere un plan de migración independiente. La prueba local no valida la conectividad de GitHub ni los permisos de la máquina de destino.

## Demo 04 con descarga desde GitHub

El comando `java -cp target/classes distribucion/Empaquetar.java internet $jar $jar ..\DemoInternet` crea un conjunto de tres archivos en la subcarpeta `publicar`. El ZIP de inicio contiene la versión 1.0.0. La ficha y el JAR de la 1.0.1 se descargan desde la etiqueta de prueba `v1.0.1-prueba.1`. Esta demo solo consulta esa etiqueta, con su propia clave pública. Cada empaquetado genera un par temporal distinto. Conservá juntos los tres archivos de una misma ejecución.

Al abrir la demo por primera vez se crea una base local con dos clientes y dos servicios de ejemplo. El programa rechaza una base previa que no pertenezca a la demo. Para probar el saldo, registrá una unidad de Etiquetas para Taller Sur por $32.500 con una entrega de $12.000. Tras actualizar deben quedar $20.500 pendientes. Abrí la carpeta de respaldos y verificá que exista una copia anterior al reinicio.

La prueba automática de descarga se ejecuta desde una extracción nueva, con el JAR inicial en el classpath y el código fuente de `ProbarInternet.java` en una ruta externa. Consulta el canal de prueba, verifica la firma y la descarga, crea un respaldo y verifica los saldos en la copia y en la base de ejemplo. No modifica instalaciones existentes.

## Actualización estable 1.0.1

El historial permite combinar la búsqueda por cliente, número o detalle con el estado del pago. La actualización utiliza el esquema existente y los mismos importes en centavos. La demo anterior conserva su propia clave y su etiqueta de prueba.

El titular firma localmente el paquete. Las herramientas de escritorio de `distribucion/casa` preparan la prueba doméstica. Una instalación independiente usa una nueva firma y una copia verificada de la base de ejemplo si la firma de la prueba anterior se perdió. El respaldo de la clave se guarda por separado. La clave privada y la contraseña permanecen fuera de GitHub.

El flujo de publicación comprueba los archivos firmados y publica solo `actualizacion.mg` y `Multigrafica-1.0.1.jar`. Los identificadores temporales de objetos del flujo corresponden a esta entrega. Para verificarla después de su publicación, descargá ambos adjuntos desde GitHub Releases a una carpeta nueva y comprobá los hashes con los valores del flujo. Desde la raíz del proyecto, en PowerShell con Java 17 y Maven, ejecutá lo siguiente. El último argumento comprueba la oferta de actualización en línea mientras 1.0.1 sea la última versión estable. Omitilo para la comprobación local.

```powershell
mvn clean test
$dir = "..\Entrega-1.0.1"
java "-Dfile.encoding=UTF-8" -cp "target/classes;$dir\Multigrafica-1.0.1.jar" distribucion/VerificarEntrega.java $dir 1.0.1 1.0.0
```

La comprobación de la entrega complementa la verificación de la aplicación instalada. Esa aplicación usa la clave pública que recibió con su instalador y exige que coincida antes de aceptar una actualización.
