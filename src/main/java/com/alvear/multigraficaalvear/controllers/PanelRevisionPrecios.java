package com.alvear.multigraficaalvear.controllers;

import com.alvear.multigraficaalvear.servicios.RevisionPrecios;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Window;

import java.util.LinkedHashMap;
import java.util.Map;

import static com.alvear.multigraficaalvear.controllers.Dialogos.parrafo;
import static com.alvear.multigraficaalvear.controllers.EstiloVentas.texto;
import static com.alvear.multigraficaalvear.controllers.TablaPrecios.*;

final class PanelRevisionPrecios extends VBox {
    private final RevisionPrecios revision;
    private final Button aplicar;
    private final Label resumen = texto("", "ayuda");
    private final Label aviso = parrafo("", "aviso-filtro");
    private final Button soloVisibles = new Button("Solo visibles");
    private final Button todos = new Button("Incluir todos");
    private final HBox franja = new HBox(9, aviso, soloVisibles, todos);
    private final Map<Integer, CheckBox> casillas = new LinkedHashMap<>();

    PanelRevisionPrecios(RevisionPrecios revision, Button aplicar, Label error, Window ventana) {
        super(12);
        this.revision = revision;
        this.aplicar = aplicar;
        var tabla = new TablaPrecios("Precio actual", "Precio nuevo");
        tabla.setId("revisionPrecios");
        for (var cambio : revision.propuesta().ediciones()) {
            int id = cambio.id();
            CheckBox casilla = null;
            if (revision.multiple()) {
                casilla = new CheckBox();
                casilla.setId("incluir-" + id);
                casilla.setSelected(true);
                casilla.setMinWidth(USE_PREF_SIZE);
                casilla.setAccessibleText("Incluir " + cambio.antes().nombre() + " " + codigo(id)
                        + " · " + cambio.antes().grupo() + (revision.oculto(id) ? " · Fuera del filtro" : ""));
                casilla.setOnAction(e -> {
                    revision.incluir(id, casillas.get(id).isSelected());
                    actualizar();
                });
                casillas.put(id, casilla);
            }
            tabla.agregar(cambio, revision.oculto(id), casilla);
        }
        franja.getStyleClass().add("franja-filtro");
        franja.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(aviso, Priority.ALWAYS);
        for (var b : new Button[]{soloVisibles, todos}) {
            b.getStyleClass().add("atajo-revision");
            b.setMinWidth(USE_PREF_SIZE);
        }
        soloVisibles.setId("soloVisibles");
        todos.setId("incluirTodos");
        soloVisibles.setOnAction(e -> { revision.soloVisibles(); actualizar(); });
        todos.setOnAction(e -> { revision.incluirTodos(); actualizar(); });
        getChildren().addAll(parrafo("Revisar cambios", "titulo-edicion"), resumen);
        if (revision.multiple() || revision.ocultos() > 0) getChildren().add(franja);
        var ayuda = parrafo("Las ventas anteriores conservan sus importes. Podés deshacer el ajuste desde Últimos cambios.", "ayuda");
        ayuda.visibleProperty().bind(error.visibleProperty().not());
        ayuda.managedProperty().bind(ayuda.visibleProperty());
        double disponible = Dialogos.pantalla(ventana).getVisualBounds().getHeight() - 370;
        double altura = Math.min(42 + 66.0 * revision.propuesta().ediciones().size(), Math.max(110, disponible));
        getChildren().addAll(desplazar(tabla, altura), ayuda, error);
        actualizar();
    }

    private static void mostrar(Node n, boolean mostrar) {
        n.setVisible(mostrar);
        n.setManaged(mostrar);
    }

    private void actualizar() {
        casillas.forEach((id, casilla) -> casilla.setSelected(revision.incluido(id)));
        int cantidad = revision.cantidad();
        int ocultos = revision.ocultos();
        var total = cantidad + (cantidad == 1 ? " servicio" : " servicios");
        resumen.setText(revision.propuesta().titulo() + " · " + total);
        aplicar.setText(cantidad == 0 ? "Aplicar" : "Aplicar a " + total);
        aplicar.setDisable(cantidad == 0);
        mostrar(soloVisibles, ocultos > 0 && cantidad > ocultos);
        mostrar(todos, cantidad < casillas.size());
        franja.pseudoClassStateChanged(PseudoClass.getPseudoClass("advertencia"), ocultos > 0);
        if (ocultos > 0) {
            aviso.setText(ocultos == 1 ? "Se ajustará 1 servicio fuera del filtro."
                    : "Se ajustarán " + ocultos + " servicios fuera del filtro.");
        } else if (cantidad == 0) {
            aviso.setText("Marcá al menos un servicio para aplicar el ajuste.");
        } else {
            aviso.setText("Se actualizarán solo los servicios marcados.");
        }
    }
}
