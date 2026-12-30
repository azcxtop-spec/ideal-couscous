package dev.nebula.client;

/** Slider (min < max) albo checkbox (min == max == 0, wartość 0/1). */
public class Setting {
    public final String name;
    public final float min, max, def;
    public float value;
    public String[] modes;
    public String unit = "";
    /** Miejsca po przecinku przy sliderze. */
    int decimals;

    private Setting(String name, float min, float max, float def) {
        this.name = name;
        this.min = min;
        this.max = max;
        this.def = def;
        this.value = def;
    }

    static Setting slider(String name, float min, float max, float def) {
        return new Setting(name, min, max, def);
    }

    static Setting check(String name, boolean def) {
        return new Setting(name, 0, 0, def ? 1 : 0);
    }

    static Setting mode(String name, String... modes) {
        Setting s = new Setting(name, 0, modes.length - 1, 0);
        s.modes = modes;
        return s;
    }

    Setting unit(String u) {
        unit = u;
        return this;
    }

    Setting decimals(int n) {
        decimals = n;
        return this;
    }

    public boolean isCheck() { return min == max; }
    public boolean on() { return value > 0.5f; }
}
