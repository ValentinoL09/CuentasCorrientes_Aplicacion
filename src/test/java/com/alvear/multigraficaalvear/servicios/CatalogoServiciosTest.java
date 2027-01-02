package com.alvear.multigraficaalvear.servicios;

import com.alvear.multigraficaalvear.config.DatabaseInitializer;
import com.alvear.multigraficaalvear.daos.ServicioDAO;
import com.alvear.multigraficaalvear.servicios.CatalogoServicios.Cambio;
import com.alvear.multigraficaalvear.servicios.RepositorioServicios.Entrada;
import com.alvear.multigraficaalvear.models.FichaServicio;
import org.junit.jupiter.api.*;
import java.sql.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static com.alvear.multigraficaalvear.servicios.ConsultaServicios.*;
import static com.alvear.multigraficaalvear.servicios.AjustePrecios.*;

class CatalogoServiciosTest {
    private Connection db;
    private ServicioDAO dao;
    private CatalogoServicios catalogo;

    @BeforeEach void preparar() throws Exception {
        db = DriverManager.getConnection("jdbc:sqlite::memory:");
        DatabaseInitializer.initializeDatabase(db);
        dao = new ServicioDAO(db);
        catalogo = new CatalogoServicios(dao);
        sql("""
            INSERT INTO servicios(nombre,categoria,precio_sugerido,detalle)
            VALUES ('Lona','Impresión',46500,'Detalle original'),('Vinilo','Corte',3450.50,NULL),
                   ('Cartel','Fachada',NULL,NULL),('Diseño',NULL,0,NULL)
            """);
    }

    @AfterEach void cerrar() throws Exception { db.close(); }
    private void sql(String texto) throws SQLException { try (var s=db.createStatement()) { s.execute(texto); } }
    private FichaServicio ficha(int id) throws SQLException {
        return dao.catalogo().stream().filter(e -> e.id()==id).findFirst().orElseThrow().ficha();
    }
    private Cambio lote(String pct) throws SQLException {
        return anticipar(List.of(ficha(1),ficha(2)),porcentaje(pct,false));
    }

    @Test void filtraSinTildeYAdmiteCodigo() throws Exception {
        var lista=dao.catalogo();
        assertEquals(1,filtrar(lista," IMPRESION ",null,Orden.USO).get(0).id());
        assertEquals(2,filtrar(lista,"#002",null,Orden.MAYOR).get(0).id());
        assertEquals(0,filtrar(lista,"lona","Corte",Orden.NOMBRE).size());
        assertEquals(2,filtrar(lista,"",null,Orden.MENOR).get(0).id());
        assertEquals(4,filtrar(lista,"diseno","Sin categoría",Orden.NOMBRE).get(0).id());
    }

    @Test void ajusteExactoConMedioCentavoYDeshacer() throws Exception {
        var antes=dao.catalogo();
        var propuesta=lote("1");
        assertEquals(antes,dao.catalogo());
        var aplicado=catalogo.aplicar(propuesta);
        assertEquals(348501,ficha(2).centavos());
        assertEquals(4696500,ficha(1).centavos());
        assertEquals(1,catalogo.historial().size());
        catalogo.deshacer(aplicado);
        assertEquals(antes,dao.catalogo());
    }

    @Test void porcentajeDecimalYLimites() throws Exception {
        var cambio=anticipar(List.of(ficha(1)), porcentaje("12,5",true));
        assertEquals(4068750,cambio.ediciones().get(0).despues().centavos());
        for (String n : List.of("-1","0","100","101","2.5","1,333","","NaN"))
            assertThrows(IllegalArgumentException.class,()->porcentaje(n,true));
        assertThrows(IllegalArgumentException.class,()->anticipar(List.of(ficha(1).conPrecio(1)),porcentaje("95",true)));
        assertThrows(IllegalArgumentException.class,()->anticipar(List.of(ficha(1).conPrecio(900000000000000L)),porcentaje("80",false)));
        assertThrows(IllegalArgumentException.class,()->anticipar(List.of(ficha(1).conPrecio(1)),porcentaje("5",false)));
    }

    @Test void rechazaPrecioVacioExceptoACotizar() throws Exception {
        for (String x : List.of("", "0", "-50", "55,444","100.50"))
            assertThrows(IllegalArgumentException.class,()->FichaServicio.editar(null,"Prueba","",false,x));
        assertTrue(FichaServicio.editar(null,"Prueba","",true,"").cotizar());
        assertThrows(IllegalArgumentException.class,()->FichaServicio.editar(null,"   ","",true,""));
        assertTrue(ficha(3).cotizar());
        assertTrue(ficha(4).cotizar());
        assertThrows(IllegalArgumentException.class,()->anticipar(List.of(ficha(1),ficha(3)),porcentaje("10",false)));
        assertEquals(123450,FichaServicio.editar(null,"Cartel","",false,"1.234,50").centavos());
    }

    @Test void siFallaSegundaFilaRevierteTodo() throws Exception {
        var datos=dao.catalogo();
        sql("CREATE TRIGGER fallo BEFORE UPDATE ON servicios WHEN OLD.id=2 BEGIN SELECT RAISE(ABORT,'fallo simulado'); END");
        assertThrows(SQLException.class,()->catalogo.aplicar(lote("10")));
        assertEquals(datos,dao.catalogo());
        assertTrue(catalogo.historial().isEmpty());
        assertTrue(db.getAutoCommit());
    }

    @Test void alDeshacerUnLoteConEdicionExternaNadaQuedaAMedias() throws Exception {
        var c=catalogo.aplicar(lote("15"));
        sql("UPDATE servicios SET precio_sugerido=111 WHERE id=2");
        var estado=dao.catalogo();
        assertThrows(IllegalArgumentException.class,()->catalogo.deshacer(c));
        assertEquals(estado,dao.catalogo());
        assertEquals(List.of(c),catalogo.historial());
    }

    @Test void protegeOrdenPorServicioYPermiteDeshacerIndependientes() throws Exception {
        var lote=catalogo.aplicar(lote("10"));
        var otro=catalogo.editar(ficha(3),ficha(3).conPrecio(600000));
        var ultimo=catalogo.editar(ficha(1),ficha(1).conPrecio(6000000));
        assertFalse(catalogo.reversible(lote));
        assertThrows(IllegalArgumentException.class,()->catalogo.deshacer(lote));
        catalogo.deshacer(otro);
        catalogo.deshacer(ultimo);
        assertEquals(5115000,ficha(1).centavos());
        catalogo.deshacer(lote);
        assertEquals(4650000,ficha(1).centavos());
    }

    @Test void conservaCincoCambiosYDetalleAlRestaurar() throws Exception {
        for(int i=1;i<=6;i++)catalogo.editar(ficha(1),ficha(1).conPrecio(500000+i));
        assertEquals(5,catalogo.historial().size());
        var original=ficha(1);
        var baja=catalogo.editar(original,null);
        catalogo.deshacer(baja);
        assertEquals(original,ficha(1));
        assertEquals("Detalle original",ficha(1).detalle());
    }

    @Test void noEliminaNiDeshaceAltaUsadaAunqueSeaVentaPagada() throws Exception {
        var c=catalogo.editar(null,FichaServicio.editar(null,"Prueba",null,false,"20"));
        sql("INSERT INTO ventas(id,fecha,monto_total,monto_recibido) VALUES(2,'2026-12-20',20,20)");
        sql("INSERT INTO detalle_ventas(venta_id,servicio_id,cantidad,precio_unitario) VALUES(2,"+c.primero()+",1,20)");
        sql("PRAGMA foreign_keys=OFF");
        assertThrows(IllegalArgumentException.class,()->catalogo.deshacer(c));
        assertThrows(IllegalArgumentException.class,()->catalogo.editar(ficha(c.primero()),null));
        assertEquals(1,catalogo.historial().size());
        assertEquals(2000,ficha(c.primero()).centavos());
    }

    @Test void muestraTresUltimasSinContarDosVecesUnaVenta() throws Exception {
        for(int i=1;i<=4;i++){
            sql("INSERT INTO ventas(id,fecha) VALUES("+i+",'2026-12-24')");
            sql("INSERT INTO detalle_ventas(venta_id,servicio_id,cantidad,precio_unitario) VALUES("+i+",1,3,20),("+i+",1,2,21)");
        }
        Entrada e=dao.catalogo().stream().filter(x->x.id()==1).findFirst().orElseThrow();
        assertEquals(4,e.ventas());
        assertEquals(3,e.recientes().size());
        assertEquals(4,e.recientes().get(0).venta());
        assertEquals(2000,e.recientes().get(0).minimo());
        assertEquals(2100,e.recientes().get(0).maximo());
    }

    @Test void soloIconoEsUnCambioReversibleYConservaElDetalle() throws Exception {
        var antes = ficha(1);
        assertNull(antes.icono());
        var cambio = catalogo.editar(antes, antes.conIcono("impresion"));
        assertEquals("impresion", ficha(1).icono());
        assertEquals(antes.detalle(), ficha(1).detalle());
        assertEquals(antes.precio(), ficha(1).precio());
        catalogo.deshacer(cambio);
        assertEquals(antes, ficha(1));
    }

    @Test void iconoManualSeMantieneAlRenombrarAjustarYReabrir() throws Exception {
        var original = ficha(1);
        catalogo.editar(original, original.conIcono("bandera"));
        var editada = FichaServicio.editar(ficha(1), "Cartel nuevo", "Otros", false, "800");
        catalogo.editar(ficha(1), editada);
        var precios = catalogo.aplicar(lote("10"));
        DatabaseInitializer.initializeDatabase(db);
        var venta = new ServicioDAO(db).listarTodos().stream().filter(s -> s.getId() == 1).findFirst().orElseThrow();
        assertEquals("bandera", venta.getIcono());
        assertEquals(880, venta.getPrecioSugerido());
        catalogo.deshacer(precios);
        assertEquals(editada, ficha(1));
        assertEquals("bandera", ficha(1).icono());
        var auto = catalogo.editar(ficha(1), ficha(1).conIcono(null));
        assertNull(ficha(1).icono());
        catalogo.deshacer(auto);
        assertEquals(editada, ficha(1));
    }

    @Test void unServicioACotizarSeRecuperaConSuIcono() throws Exception {
        var alta = catalogo.editar(null, FichaServicio.editar(null, "Prueba", "", true, "")
                .conIcono("corporeas"));
        int id = alta.primero();
        var borrado = catalogo.editar(ficha(id), null);
        catalogo.deshacer(borrado);
        assertEquals("corporeas", ficha(id).icono());
        assertTrue(ficha(id).cotizar());
    }

    @Test void noSobrescribeUnaEleccionExterna() throws Exception {
        var propuesta = lote("8");
        sql("UPDATE servicios SET icono='calco' WHERE id=2");
        assertThrows(IllegalArgumentException.class, () -> catalogo.aplicar(propuesta));
        assertEquals("calco", ficha(2).icono());
        assertEquals(4650000, ficha(1).centavos());
    }

    @Test void noGuardaUnaEdicionSinCambios() throws Exception {
        assertNull(catalogo.editar(ficha(1), ficha(1)));
        assertTrue(catalogo.historial().isEmpty());
    }

    @Test void aumentoCeroNoPermiteAplicar() {
        assertThrows(IllegalArgumentException.class, () -> porcentaje("0,00", false));
    }

    @Test void ajustarSoloElVisibleConservaLaVentaYElPrecioDelHomonimo() throws Exception {
        sql("UPDATE servicios SET nombre='Impresión', precio_sugerido=12500 WHERE id IN (1,2)");
        sql("INSERT INTO ventas(id,fecha,monto_total,monto_recibido) VALUES(1,'2026-12-27',10000,0)");
        sql("INSERT INTO detalle_ventas(venta_id,servicio_id,cantidad,precio_unitario) VALUES(1,1,1,10000)");
        var antes = catalogo.listar();
        var revision = new RevisionPrecios(lote("10"), filtrar(antes, "#001", null, Orden.USO));
        revision.soloVisibles();
        var confirmado = catalogo.aplicar(revision.confirmar());
        assertEquals(1375000, ficha(1).centavos());
        assertEquals(1250000, ficha(2).centavos());
        assertEquals(1, confirmado.ediciones().size());
        try (var st = db.createStatement();
             var venta = st.executeQuery("SELECT nombre_servicio, precio_unitario FROM detalle_ventas WHERE venta_id=1")) {
            assertTrue(venta.next());
            assertEquals("Impresión", venta.getString(1));
            assertEquals(10000, venta.getDouble(2));
        }
        catalogo.deshacer(confirmado);
        assertEquals(antes, catalogo.listar());
    }

    @Test void cambiosExternosEnUnaFilaExcluidaSeConservanInclusoAlDeshacer() throws Exception {
        var revision = new RevisionPrecios(lote("10"), catalogo.listar());
        revision.incluir(2, false);
        sql("UPDATE servicios SET precio_sugerido=777 WHERE id=2");
        var cambio = catalogo.aplicar(revision.confirmar());
        assertEquals(77700, ficha(2).centavos());
        catalogo.deshacer(cambio);
        assertEquals(77700, ficha(2).centavos());
        assertEquals(4650000, ficha(1).centavos());
    }

    @Test void puedeDeshacerUnLoteParcialAunqueHayaEditadoLaFilaExcluida() throws Exception {
        var r = new RevisionPrecios(lote("10"), catalogo.listar());
        r.incluir(1, false);
        var aplicado = catalogo.aplicar(r.confirmar());
        catalogo.editar(ficha(1), ficha(1).conPrecio(700000));
        assertTrue(catalogo.reversible(aplicado));
        catalogo.deshacer(aplicado);
        assertEquals(700000, ficha(1).centavos());
        assertEquals(345050, ficha(2).centavos());
    }

    @Test void siCambiaUnPrecioIncluidoSeRechazaTodoSinAgregarHistorial() throws Exception {
        var r = new RevisionPrecios(lote("10"), catalogo.listar());
        sql("UPDATE servicios SET precio_sugerido=42 WHERE id=2");
        assertThrows(IllegalArgumentException.class, () -> catalogo.aplicar(r.confirmar()));
        assertEquals(4650000, ficha(1).centavos());
        assertEquals(4200, ficha(2).centavos());
        assertTrue(catalogo.historial().isEmpty());
    }
}
