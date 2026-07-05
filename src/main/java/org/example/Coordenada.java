package org.example;

import java.util.Objects;

public class Coordenada {
    private final int x;
    private final int y;

    public Coordenada(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public static Coordenada de(double x, double y) {
        return new Coordenada((int) Math.round(x), (int) Math.round(y));
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int distanciaA(Coordenada outra) {
        return Math.abs(x - outra.x) + Math.abs(y - outra.y);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Coordenada)) {
            return false;
        }
        Coordenada that = (Coordenada) o;
        return x == that.x && y == that.y;
    }

    @Override
    public int hashCode() {
        return Objects.hash(x, y);
    }
}
