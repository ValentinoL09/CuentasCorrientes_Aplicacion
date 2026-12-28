import javafx.application.*;
import javafx.concurrent.Task;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.image.*;
import javafx.scene.layout.*;
import javafx.scene.text.Font;
import javafx.stage.*;
import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.*;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

abstract class Asistente extends Application {
    static final String RECURSOS="/com/alvear/multigraficaalvear/";
    static final String TINTA="#251f36", SUAVE="#625c73", VIOLETA="#6032b0";
    final VBox cuerpo = new VBox(13);
    final Label error = texto("",13,"#9c3918",false);
    final HBox pie = new HBox(10);
    final Path carpeta=Path.of("").toAbsolutePath().normalize();
    final Path usuario=Path.of(System.getenv("LOCALAPPDATA")).toAbsolutePath().normalize();
    Stage ventana;
    boolean ocupado;
    abstract void presentar();

    @Override public final void start(Stage v) {
        this.ventana=v;
        for(String nombre: new String[]{"Inter_400Regular.ttf","Inter_700Bold.ttf"})
            Font.loadFont(getClass().getResource(RECURSOS+"fonts/"+nombre).toExternalForm(),13);
        Image logo=new Image(getClass().getResource(RECURSOS+"images/logo.jpg").toExternalForm());
        v.getIcons().add(logo);
        var cabecera=new HBox(12);
        cabecera.setPadding(new Insets(14,24,14,24));
        cabecera.setAlignment(Pos.CENTER_LEFT);
        cabecera.setStyle("-fx-background-color:#20082a;");
        var marca=new VBox(4,texto("Multigráfica",21,"white",true),texto("A L V E A R    /    P R U E B A   E N   C A S A",10,"#dfc7ff",true));
        marca.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(marca,Priority.ALWAYS);
        var imagen=new ImageView(new Image(getClass().getResource(RECURSOS+"images/menu/impresora.png").toExternalForm(),155,78,true,true));
        cabecera.getChildren().addAll(marca,imagen);
        pie.setAlignment(Pos.CENTER_RIGHT);
        pie.setPadding(new Insets(14,24,15,24));
        pie.setStyle("-fx-background-color:white;-fx-border-color:#e4dfee;-fx-border-width:1 0 0 0;");
        cuerpo.setPadding(new Insets(22,26,16,26));
        cuerpo.setStyle("-fx-background-color:white;");
        error.managedProperty().bind(error.visibleProperty());
        error.setVisible(false);
        var scroll=new ScrollPane(cuerpo);
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setStyle("-fx-background-color:white;-fx-padding:0;-fx-background-insets:0;");
        var raiz=new BorderPane(scroll,cabecera,null,pie,null);
        raiz.setStyle("-fx-font-family:'Inter';-fx-font-size:14px;-fx-background-color:white;");
        var pantalla=Screen.getPrimary().getVisualBounds();
        v.setScene(new Scene(raiz,Math.min(570,pantalla.getWidth()-40),Math.min(604,pantalla.getHeight()-65)));
        v.setTitle("Multigráfica Alvear · Instalación 1.0.0");
        v.setMinWidth(Math.min(475,pantalla.getWidth()-20));
        v.setMinHeight(Math.min(440,pantalla.getHeight()-50));
        v.setOnCloseRequest(e->{if(ocupado)e.consume();});
        if (!"64".equals(System.getProperty("sun.arch.data.model")) ||
                !"amd64".equalsIgnoreCase(System.getProperty("os.arch")) &&
                !"x86_64".equalsIgnoreCase(System.getProperty("os.arch"))) {
            encabezado("JAVA","Se necesita Java x64","Usá Windows de 64 bits con un procesador Intel o AMD y Temurin JDK 21 para Windows x64.");
            acciones(boton("Cerrar",true,Platform::exit));
        } else presentar();
        v.show();
    }

    static Label texto(String s,int px,String color,boolean negrita) {
        var l=new Label(s);
        l.setWrapText(true); l.setMaxWidth(Double.MAX_VALUE);l.setMinHeight(Region.USE_PREF_SIZE);
        l.setStyle("-fx-font-size:"+px+"px;-fx-text-fill:"+color+";-fx-font-weight:"+
                (negrita?"bold":"normal")+";-fx-line-spacing:2;");
        return l;
    }

    void encabezado(String paso,String titulo,String bajada){
        cuerpo.getChildren().setAll(new VBox(5,texto(paso,12,VIOLETA,true),texto(titulo,23,TINTA,true)),texto(bajada,14,SUAVE,false));
        error.setVisible(false);
    }
    void nota(String titulo,String descripcion){
        var caja=new VBox(6,texto(titulo,14,TINTA,true),texto(descripcion,13,SUAVE,false));
        caja.setPadding(new Insets(12,15,12,15));
        caja.setStyle("-fx-background-color:#f6f3fc;-fx-background-radius:11;");
        cuerpo.getChildren().add(caja);
    }
    void aviso(String s){error.setText(s);error.setVisible(true);}
    void acciones(Button... botones){
        cuerpo.getChildren().remove(error);cuerpo.getChildren().add(error);
        pie.getChildren().setAll(botones);
    }
    static Button boton(String titulo,boolean principal,Runnable alPulsar){
        Button btn=new Button(titulo);
        String estilo="-fx-cursor:hand;-fx-font-size:13px;-fx-padding:12 16;-fx-font-weight:bold;-fx-background-radius:9;-fx-background-insets:0;";
        btn.setStyle(estilo+(principal?"-fx-background-color:#6032b0;-fx-text-fill:white;":
                "-fx-background-color:#f1ecfb;-fx-text-fill:#562a9f;"));
        btn.setOnAction(e->alPulsar.run());
        return btn;
    }
    void mostrarCarpeta(Path dir){
        try{ Desktop.getDesktop().open(dir.toFile()); }
        catch(Exception e){aviso("Abrí en el Explorador de archivos la carpeta "+dir);}
    }
    <V> void trabajar(String mensaje,Callable<V> tarea,Consumer<V> listo){
        if (ocupado) return;
        ocupado=true;
        var anteriores=pie.getChildren().toArray(new Node[0]);
        pie.getChildren().setAll(texto(mensaje,13,VIOLETA,true),new ProgressBar());
        cuerpo.setDisable(true);error.setVisible(false);
        Task<V> t=new Task<>(){protected V call() throws Exception{return tarea.call();}};
        t.setOnSucceeded(e->{ocupado=false;cuerpo.setDisable(false);listo.accept(t.getValue());});
        t.setOnFailed(e->{
            ocupado=false;cuerpo.setDisable(false);pie.getChildren().setAll(anteriores);
            var problema=t.getException();
            String motivo=problema instanceof IOException || problema instanceof IllegalArgumentException
                    ? problema.getMessage():"Revisá la firma, la instalación de Java y los archivos extraídos.";
            aviso("No se pudo completar la operación. "+motivo);
        });
        new Thread(t,"Multigrafica-instalacion").start();
    }
}
