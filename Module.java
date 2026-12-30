package dev.nebula.client;

import java.util.ArrayList;
import java.util.List;

public class Module {
    public enum Category { COMBAT, MOVEMENT, PLAYER, RENDER, HUD }

    public final String name;
    public final String description;
    public final Category category;
    public final List<Setting> settings = new ArrayList<>();
    public boolean enabled;
    public boolean expanded;
    public int key = -1;
    boolean keyWasDown;

    Module(String name, String description, Category category, boolean enabled) {
        this.name = name;
        this.description = description;
        this.category = category;
        this.enabled = enabled;
    }

    Module with(Setting... s) {
        settings.addAll(List.of(s));
        return this;
    }
}
