package org.example.nopolearmsindoors;

import com.wurmonline.modloader.interfaces.WurmServerMod;
import com.wurmonline.modloader.interfaces.Configurable;
import com.wurmonline.server.Server;
import com.wurmonline.server.combat.CombatEngine;
import com.wurmonline.server.creatures.Creature;
import com.wurmonline.server.items.Item;
import com.wurmonline.server.skills.Skill;
import com.wurmonline.server.structures.Structure;
import com.wurmonline.server.structures.Wall;
import org.gotti.wurmunlimited.modloader.classhooks.HookManager;
import org.gotti.wurmunlimited.modloader.classhooks.HookException;
import javassist.ClassPool;
import javassist.CtClass;
import javassist.CtMethod;

import java.util.Properties;

public class NoPolearmsIndoorsMod implements WurmServerMod, Configurable {

    private static double PENALTY = 10.0;

    @Override
    public void configure(Properties properties) {
        PENALTY = Double.parseDouble(properties.getProperty("penalty", "10.0"));
    }

    public NoPolearmsIndoorsMod() {
        try {
            ClassPool classPool = HookManager.getInstance().getClassPool();
            CtClass combatEngineClass = classPool.get("com.wurmonline.server.combat.CombatEngine");

            // Modify getCombatRating
            for (CtMethod m : combatEngineClass.getDeclaredMethods("getCombatRating")) {
                m.insertBefore("{ $_ = org.example.nopolearmsindoors.NoPolearmsIndoorsMod.checkAndModifyCombatRating($_, $1); }");
            }

        } catch (Exception e) {
            throw new HookException(e);
        }
    }

    public static double checkAndModifyCombatRating(double combatRating, Creature creature) {
        try {
            if (creature == null) return combatRating;
            if (creature.getPower() > 1) return combatRating; // Skip GMs

            if (isRealEnclosedStructure(creature)) {
                Item weapon = creature.getPrimWeapon();
                if (weapon != null) {
                    Skill skill = weapon.getPrimarySkill();
                    if (skill != null && isPolearmSkill(skill.getName().toLowerCase())) {
                        combatRating -= PENALTY;
                        if (combatRating < 0) combatRating = 0;
                        if (Server.getInstance().isDebug()) {
                            creature.getCommunicator().sendSafeServerMessage(
                                "Polearms are less effective indoors! (" + PENALTY + " CR penalty)"
                            );
                        }
                    }
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
        return combatRating;
    }

    private static boolean isPolearmSkill(String name) {
        return name.contains("polearm") ||
               name.contains("long spear") ||
               name.contains("halberd") ||
               name.contains("staff");
    }

    private static boolean isRealEnclosedStructure(Creature c) {
        Structure structure = c.getCurrentTile().getStructure();
        if (structure == null) return false;
        if (!structure.isTypeHouse()) return false;

        return structure.getWalls().stream()
                .filter(w -> !w.isArch() && !w.isFence() && !w.isParapet() && !w.isOpening())
                .findAny()
                .isPresent();
    }
}
