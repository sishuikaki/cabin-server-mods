package dev.cabin.bot;

import com.mojang.authlib.GameProfile;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.GameType;
import net.minecraftforge.common.util.FakePlayer;

import java.util.Locale;

/**
 * Pure server-side invulnerable standing bot backed by Forge's FakePlayer.
 * Appears as a live non-spectator Survival player for vanilla BaseSpawner proximity checks,
 * while ignoring all damage, fire, knockback, and hostile mob targeting.
 */
public class CabinBotPlayer extends FakePlayer {
    private final String botName;

    public CabinBotPlayer(ServerLevel level, String botName) {
        super(level, new GameProfile(UUIDUtil.m_235879_("CabinBot:" + botName.toLowerCase(Locale.ROOT)), botName));
        this.botName = botName;
        this.f_8941_.m_143473_(GameType.SURVIVAL);
        this.m_150110_().f_35934_ = true;
        this.m_20331_(true);
        this.m_20242_(true);
    }

    public String getBotName() {
        return botName;
    }

    @Override
    public void m_8119_() {
        // Intentionally empty: avoid hunger, suffocation, drowning, and per-tick player overhead.
    }

    @Override
    public boolean m_6673_(DamageSource source) {
        return true;
    }

    @Override
    public boolean m_6469_(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean m_142066_() {
        // Hostile mobs (Blazes, Ghasts, Piglins, etc.) ignore this bot completely.
        return false;
    }

    @Override
    public boolean m_5825_() {
        return true;
    }

    @Override
    public boolean m_6094_() {
        return false;
    }

    @Override
    public void m_5997_(double dx, double dy, double dz) {
        // Cannot be pushed by mobs, water, or explosions.
    }

    @Override
    public boolean m_5833_() {
        return false;
    }

    @Override
    public boolean m_7500_() {
        return false;
    }

    @Override
    public boolean m_6084_() {
        return !this.m_213877_();
    }

    @Override
    public Component m_8957_() {
        return Component.m_237113_("[Bot] " + botName).m_130940_(ChatFormatting.AQUA);
    }
}
