package MainServer.services;

import MainServer.controllers.CharacterController;
import MainServer.models.CharacterClass;
import MainServer.models.PlayerState;

import java.util.Collection;
import java.util.concurrent.ConcurrentHashMap;

public class CombatManager {

    private static final int RESPAWN_HP_PERCENT = 50;
    private static final double MELEE_DAMAGE_MULTIPLIER = 1.0;
    private static final double RANGED_DAMAGE_MULTIPLIER = 0.85;
    private static final double MAGIC_DAMAGE_MULTIPLIER = 1.2;

    private final WorldState worldState;
    private final ConcurrentHashMap<String, Long> lastAttackTimes = new ConcurrentHashMap<>();

    public CombatManager(WorldState worldState) {
        this.worldState = worldState;
    }

    public AttackResult processAttack(String attackerId, String targetId, String attackType) {
        PlayerState attacker = worldState.getPlayerState(attackerId);
        PlayerState target = worldState.getPlayerState(targetId);

        if (attacker == null || target == null) {
            System.err.println("[COMBAT] Invalid attack: attacker or target not found");
            return null;
        }

        if (target.isDead()) {
            System.err.println("[COMBAT] Target is already dead: " + targetId);
            return null;
        }

        CharacterClass attackerClass = CharacterController.findById(attacker.getCharacterId());
        if (attackerClass == null) {
            System.err.println("[COMBAT] Unknown attacker class: " + attacker.getCharacterId());
            return null;
        }

        long now = System.currentTimeMillis();
        Long lastAttack = lastAttackTimes.get(attackerId);
        if (lastAttack != null && (now - lastAttack) < attackerClass.getAttackCooldown()) {
            System.err.println("[COMBAT] Attack on cooldown for: " + attackerId);
            return null;
        }

        double distance = distance(attacker.getX(), attacker.getY(), target.getX(), target.getY());
        int attackRange = attackerClass.getAttackRange() != null ? attackerClass.getAttackRange() : 55;
        if (distance > attackRange) {
            System.err.println("[COMBAT] Target out of range: " + distance + " > " + attackRange);
            return null;
        }

        int oldHp = target.getHp();
        int damage = calculateDamage(attacker, target, attackType);
        target.setHp(Math.max(0, target.getHp() - damage));
        boolean died = target.getHp() <= 0;
        if (died) {
            target.setDead(true);
        }

        System.out.println("[ATTACK] attacker=" + attackerId + " target=" + targetId + " damage=" + damage);
        System.out.println("[HP_UPDATE] player=" + targetId + " old hp=" + oldHp + " new hp=" + target.getHp());
        if (died) {
            System.out.println("[DEATH] player=" + targetId);
        }

        lastAttackTimes.put(attackerId, now);

        return new AttackResult(attackerId, targetId, damage, died, attackType);
    }

    public String findNearestTarget(String attackerId) {
        PlayerState attacker = worldState.getPlayerState(attackerId);
        if (attacker == null) return null;

        CharacterClass attackerClass = CharacterController.findById(attacker.getCharacterId());
        int attackRange = (attackerClass != null && attackerClass.getAttackRange() != null)
            ? attackerClass.getAttackRange() : 55;

        String nearestId = null;
        double nearestDist = Double.MAX_VALUE;

        Collection<PlayerState> allPlayers = worldState.getAllPlayerStates();
        for (PlayerState ps : allPlayers) {
            if (ps.getPlayerId().equals(attackerId)) continue;
            if (ps.isDead()) continue;
            double dist = distance(attacker.getX(), attacker.getY(), ps.getX(), ps.getY());
            if (dist <= attackRange && dist < nearestDist) {
                nearestDist = dist;
                nearestId = ps.getPlayerId();
            }
        }
        return nearestId;
    }

    public void respawnPlayer(String playerId) {
        PlayerState state = worldState.getPlayerState(playerId);
        if (state == null) return;

        int respawnHp = Math.max(1, state.getMaxHp() * RESPAWN_HP_PERCENT / 100);
        state.setHp(respawnHp);
        state.setDead(false);
        state.setX(464);
        state.setY(982);
        state.setFacingDirection("south");
        state.setCurrentAnimation("idle");
        state.setAttackState("idle");
        state.setMoving(false);
    }

    private int calculateDamage(PlayerState attacker, PlayerState target, String attackType) {
        double multiplier = switch (attackType != null ? attackType : "melee") {
            case "ranged" -> RANGED_DAMAGE_MULTIPLIER;
            case "magic" -> MAGIC_DAMAGE_MULTIPLIER;
            default -> MELEE_DAMAGE_MULTIPLIER;
        };

        int baseDamage = (int) (attacker.getAttack() * multiplier);
        int defenseReduction = (int) (target.getDefense() * 0.5);
        return Math.max(1, baseDamage - defenseReduction);
    }

    private double distance(double x1, double y1, double x2, double y2) {
        double dx = x1 - x2;
        double dy = y1 - y2;
        return Math.sqrt(dx * dx + dy * dy);
    }

    public static class AttackResult {
        private final String attackerId;
        private final String targetId;
        private final int damage;
        private final boolean targetDied;
        private final String attackType;

        public AttackResult(String attackerId, String targetId, int damage, boolean targetDied, String attackType) {
            this.attackerId = attackerId;
            this.targetId = targetId;
            this.damage = damage;
            this.targetDied = targetDied;
            this.attackType = attackType;
        }

        public String getAttackerId() { return attackerId; }
        public String getTargetId() { return targetId; }
        public int getDamage() { return damage; }
        public boolean isTargetDied() { return targetDied; }
        public String getAttackType() { return attackType; }
    }
}
