package com.vinicin9.afterbeto;

import java.util.ArrayList;

/** Guarda até 50 estados do projeto para desfazer e refazer. */
final class EditHistory {
    private final ArrayList<String> states = new ArrayList<>();
    private int index = -1;

    void record(String state) {
        if (index >= 0 && states.get(index).equals(state)) return;
        while (states.size() > index + 1) states.remove(states.size() - 1);
        states.add(state);
        if (states.size() > 50) states.remove(0);
        index = states.size() - 1;
    }

    String undo() {
        return index > 0 ? states.get(--index) : null;
    }

    String redo() {
        return index < states.size() - 1 ? states.get(++index) : null;
    }
}
