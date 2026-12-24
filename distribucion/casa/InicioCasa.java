public final class InicioCasa {
    public static void main(String[] args) throws Exception {
        if (args.length!=1) throw new IllegalArgumentException();
        if (args[0].equals("instalar")) Instalador.main(args);
        else if (args[0].equals("preparar")) Preparador.main(args);
        else throw new IllegalArgumentException();
    }
}
