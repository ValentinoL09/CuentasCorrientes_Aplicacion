package com.alvear.multigraficaalvear.interfaz;

import javafx.application.Platform;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.InvocationInterceptor;
import org.junit.jupiter.api.extension.ReflectiveInvocationContext;

import java.lang.reflect.Method;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;

/** Comparte el toolkit hasta el fin de la suite. Cada @Test corre en el hilo de JavaFX. */
public final class EntornoFX implements BeforeAllCallback, InvocationInterceptor {
    private static final int LIMITE_SEGUNDOS = 30;

    private static final class Sesion implements ExtensionContext.Store.CloseableResource {
        private final CompletableFuture<Void> inicio = new CompletableFuture<>();

        Sesion() {
            Platform.startup(() -> {
                Platform.setImplicitExit(false);
                inicio.complete(null);
            });
        }

        @Override public void close() {
            Platform.exit();
        }
    }

    @Override public void beforeAll(ExtensionContext contexto) throws Exception {
        var almacen = contexto.getRoot().getStore(ExtensionContext.Namespace.create(EntornoFX.class));
        var sesion = almacen.getOrComputeIfAbsent(Sesion.class, clave -> new Sesion(), Sesion.class);
        sesion.inicio.get(LIMITE_SEGUNDOS, TimeUnit.SECONDS);
    }

    @Override public void interceptTestMethod(Invocation<Void> prueba, ReflectiveInvocationContext<Method> metodo,
                                               ExtensionContext contexto) throws Throwable {
        var resultado = new CompletableFuture<Void>();
        Platform.runLater(() -> {
            if (resultado.isCancelled()) return;
            var hilo = Thread.currentThread();
            var anterior = hilo.getUncaughtExceptionHandler();
            var falloEvento = new AtomicReference<Throwable>();
            try {
                // JavaFX puede comunicar excepciones de listeners sin propagarlas a Button.fire().
                hilo.setUncaughtExceptionHandler((t, error) -> falloEvento.compareAndSet(null, error));
                prueba.proceed();
                if (falloEvento.get() != null) throw falloEvento.get();
            } catch (Throwable error) {
                resultado.completeExceptionally(error);
                return;
            } finally {
                hilo.setUncaughtExceptionHandler(anterior);
            }
            resultado.complete(null);
        });
        try {
            resultado.get(LIMITE_SEGUNDOS, TimeUnit.SECONDS);
        } catch (ExecutionException error) {
            throw error.getCause();
        } catch (TimeoutException error) {
            resultado.cancel(false);
            throw new AssertionError("JavaFX no terminó " + contexto.getDisplayName() + " en 30 segundos", error);
        }
    }
}
