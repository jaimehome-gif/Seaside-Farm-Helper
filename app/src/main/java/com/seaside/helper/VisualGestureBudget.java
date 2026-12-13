package com.seaside.helper;

import java.util.HashSet;
import java.util.Set;

/**
 * Real Android-gesture budget for one user-started, no-training farm session.
 * A crop-selection tap AND a follow-up sickle drag are two separate gestures.
 * Reservations consume the budget even when Android refuses/cancels a gesture;
 * STOP never grants more attempts.
 *
 * This class never authorizes taps, purchases, or screen transitions by itself.
 */
final class VisualGestureBudget {
    static final int MAX_GESTURES=5;
    private final Set<Integer> selectedCrops=new HashSet<>();
    private final Set<Integer> draggedCrops=new HashSet<>();
    private int attempts;

    synchronized boolean reserveSelection(int cropOrdinal){
        if(cropOrdinal<=0||exhausted()||selectedCrops.contains(cropOrdinal))return false;
        selectedCrops.add(cropOrdinal);
        attempts++;
        return true;
    }

    synchronized boolean reserveToolDrag(int cropOrdinal){
        if(cropOrdinal<=0||exhausted()||!selectedCrops.contains(cropOrdinal)
                ||draggedCrops.contains(cropOrdinal))return false;
        draggedCrops.add(cropOrdinal);
        attempts++;
        return true;
    }

    synchronized int used(){return attempts;}
    synchronized int remaining(){return MAX_GESTURES-attempts;}
    synchronized boolean exhausted(){return attempts>=MAX_GESTURES;}
    synchronized int cropsSelected(){return selectedCrops.size();}
    synchronized int toolDrags(){return draggedCrops.size();}
}
