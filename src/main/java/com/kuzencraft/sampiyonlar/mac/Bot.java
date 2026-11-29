package com.kuzencraft.sampiyonlar.mac;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.scores.PlayerTeam;

/**
 * Maçta eksik oyuncunun yerine geçen bot şampiyon ({@link Botlar}). Gerçek bir {@code ServerPlayer}: şampiyon kitleri,
 * statlar, eşyalar, ölüm/doğma, skor, TP ve altın hiçbir değişiklik olmadan işler (hepsi {@code ServerPlayer} bekler).
 * Fabric'in {@link FakePlayer}'ından türer (paketleri yutan bağlantı); FakePlayer'ın "oyunda yaşamayan" varsayımları burada
 * geri alınır:
 * <ul>
 *   <li>{@link #tick}: FakePlayer'da boş; burada fizik ve canlı tick'i ({@code doTick}, gerçek oyuncuda bağlantı çağırır).</li>
 *   <li>{@link #isClientAuthoritative}: oyuncunun hareketi istemcide hesaplanır; botun istemcisi yok, sunucu hesaplar
 *       (yürüme, atılma, havaya kalkma, itilme).</li>
 *   <li>{@link #getTeam}: FakePlayer takımsız döner; bot takımını skor tablosundan okur.</li>
 *   <li>{@link #isInvulnerableTo}: FakePlayer her şeye dayanıklı; bot oyuncu gibi hasar alır.</li>
 * </ul>
 * Yapay zekâ {@link BotZeka}'da; bot sunucunun oyuncu listesine eklenir ki maç, Tab, minimap ve sis onu oyuncu sayısın.
 */
public class Bot extends FakePlayer {
	final BotZeka zeka;

	Bot(ServerLevel level, GameProfile profil, BotZeka.Zorluk zorluk, String tercih) {
		super(level, profil);
		this.zeka = new BotZeka(this, zorluk, tercih);
	}

	public BotZeka zeka() {
		return zeka;
	}

	@Override
	public void tick() {
		if (isRemoved()) return;
		// Açlık yok (LoL): gerçek oyuncu da maçta yemek yemez; bot hiç acıkmasın
		getFoodData().setFoodLevel(20);
		doTick();
	}

	@Override
	public boolean isClientAuthoritative() {
		return false;
	}

	@Override
	public PlayerTeam getTeam() {
		return level().getScoreboard().getPlayersTeam(getScoreboardName());
	}

	@Override
	public boolean isInvulnerableTo(ServerLevel level, DamageSource kaynak) {
		if (isRemoved() || isSpectator()) return true;
		if (isInvulnerable() && !kaynak.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
		if (getAbilities().invulnerable && !kaynak.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
		if (kaynak.is(DamageTypeTags.IS_FALL)) return !level.getGameRules().get(GameRules.FALL_DAMAGE);
		if (kaynak.is(DamageTypeTags.IS_DROWNING)) return !level.getGameRules().get(GameRules.DROWNING_DAMAGE);
		if (kaynak.is(DamageTypeTags.IS_FIRE)) return !level.getGameRules().get(GameRules.FIRE_DAMAGE);
		return false;
	}
}
