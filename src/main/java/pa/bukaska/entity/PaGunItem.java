package pa.bukaska.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import pa.bukaska.BukaskaExe;

/** Items with minecraft:projectile (caaadssdergg, bykaskamet, parilkakill, parilkagranata2, strikeparilka): shoot a pa:*_bullet. */
public class PaGunItem extends Item {
    private final String bullet;
    private final float cooldownSeconds;
    private final boolean infinite;

    public PaGunItem(Properties p, String bullet, float cooldownSeconds, boolean infinite) {
        super(p);
        this.bullet = bullet; this.cooldownSeconds = cooldownSeconds; this.infinite = infinite;
    }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel sl) {
            EntityType<?> t = BukaskaExe.TYPES.get(bullet);
            if (t != null && t.create(sl, EntitySpawnReason.MOB_SUMMONED) instanceof PaBullet b) {
                b.fire(player, player.getLookAngle());
                sl.addFreshEntity(b);
                // the original script re-adds the item after use ("amount++"): the gun is never consumed
            }
        }
        if (cooldownSeconds > 0) player.getCooldowns().addCooldown(stack, (int) (cooldownSeconds * 20));
        return InteractionResult.SUCCESS;
    }
}
