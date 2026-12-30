package com.irontitan.entities;

import com.irontitan.model.CharacterStats;

import java.awt.geom.Rectangle2D;

/**
 * Interface implemented by all characters capable of gym combat.
 */
public interface Combatant {
    String getName();
    CharacterStats getStats();
    double getX();
    double getY();
    boolean isKnockedOut();
    boolean isBlocking();
    Rectangle2D getHitbox();
    void receiveDamage(double rawDamage, GymCharacter attacker, double knockbackX, double knockbackY, boolean heavy);
}
