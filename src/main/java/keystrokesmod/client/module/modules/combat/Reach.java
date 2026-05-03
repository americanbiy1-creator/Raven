package keystrokesmod.client.module.modules.combat;

import keystrokesmod.client.main.Raven;
import keystrokesmod.client.module.Module;
import keystrokesmod.client.module.modules.combat.aura.KillAura;
import keystrokesmod.client.module.setting.impl.SliderSetting;
import keystrokesmod.client.module.setting.impl.TickSetting;
import keystrokesmod.client.utils.Utils;

/**
 * Reach module.
 *
 * Vanilla reach in 1.8.x is 3.0 blocks; the practical maximum useful
 * reach is 6.0 blocks (extended interaction). Instead of asking the
 * user for a raw block count, this module exposes a 0% -> 100% slider
 * where 0% leaves the reach at vanilla and 100% scales it up to the
 * maximum.
 */
public class Reach extends Module {
    public static final double VANILLA_REACH = 3.0D;
    public static final double MAX_REACH = 6.0D;

    public static SliderSetting percent;
    public static TickSetting weapon_only;
    public static TickSetting moving_only;
    public static TickSetting sprint_only;
    public static KillAura la;

    public Reach() {
        super("Reach", ModuleCategory.combat);
        this.registerSetting(percent = new SliderSetting("Percent", 50.0D, 0.0D, 100.0D, 1.0D));
        this.registerSetting(weapon_only = new TickSetting("Weapon only", false));
        this.registerSetting(moving_only = new TickSetting("Moving only", false));
        this.registerSetting(sprint_only = new TickSetting("Sprint only", false));
    }

    @Override
    public void postApplyConfig() {
        la = (KillAura) Raven.moduleManager.getModuleByClazz(KillAura.class);
    }

    /**
     * Convert a 0-100 percentage into a concrete reach value in blocks,
     * scaling linearly between vanilla and the maximum reach.
     */
    public static double percentToBlocks(double pct) {
        double clamped = Math.max(0.0D, Math.min(100.0D, pct));
        return VANILLA_REACH + (clamped / 100.0D) * (MAX_REACH - VANILLA_REACH);
    }

    public static double getReach() {
        if (la != null && la.isEnabled())
            return KillAura.reach.getInput();

        double normal = mc.playerController.extendedReach() ? 5 : 3;

        if (!Utils.Player.isPlayerInGame()
                || (weapon_only.isToggled() && !Utils.Player.isPlayerHoldingWeapon()))
            return normal;

        if (moving_only.isToggled()
                && ((double) mc.thePlayer.moveForward == 0.0D)
                && ((double) mc.thePlayer.moveStrafing == 0.0D))
            return normal;

        if (sprint_only.isToggled() && !mc.thePlayer.isSprinting())
            return normal;

        double base = percentToBlocks(percent.getInput());
        return base + (mc.playerController.extendedReach() ? 2 : 0);
    }
}
