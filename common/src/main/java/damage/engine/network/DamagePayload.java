package damage.engine.network;

public record DamagePayload(int entityId, float amount, boolean isCrit, int attackerId, String debugInfo,
                            double posX, double posY, double posZ, boolean isProjectile, boolean killed,
                            String damageTypeId, String weaponId) {
}
