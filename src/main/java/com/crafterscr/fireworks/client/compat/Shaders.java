package com.crafterscr.fireworks.client.compat;

import java.lang.reflect.Method;

/** Pregunta a Iris si hay un paquete de shaders encendido. Iris no es obligatorio: si no está instalado, la respuesta es no. */
public final class Shaders {
    private static Object iris;
    private static Method inUse;

    static {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            inUse = api.getMethod("isShaderPackInUse");
            iris = api.getMethod("getInstance").invoke(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            iris = null;
        }
    }

    private Shaders() { }

    public static boolean active() {
        if (iris == null) return false;
        try {
            return (Boolean) inUse.invoke(iris);
        } catch (ReflectiveOperationException e) {
            iris = null;
            return false;
        }
    }
}
