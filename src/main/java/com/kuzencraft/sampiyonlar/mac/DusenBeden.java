package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Dokunulmazlik;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;

/**
 * Maçta bağlantısı kopan katılımcının sahadaki bedeni (Ar-Ge 15 F23; kullanıcı kararı, 21 Kasım 2026).
 * <p>Oyuncu çıkınca Minecraft onu dünyadan kaldırır; yerine oyuncunun görünüşüyle (vanilya manken, oyuncunun kostümü ve adı)
 * bir beden kalır ve kendi üssüne <b>yürür</b> (ışınlanmaz), varınca orada bekler. LoL'de de kopan şampiyon kendiliğinden
 * üsse yürür (wiki Spawn, "Player disconnection"), ama yalnız üsse varınca hasar bağışıklığı alır; burada kullanıcının
 * kararıyla yol boyunca da <b>hasar almaz ve hedef alınamaz</b> ({@link Dokunulmazlik}, her tick tazelenir). Hedef alınamaz
 * olmasının gerekçesi: hasar almayan bedene yetenek/vuruş harcatmak, minyon/kule saldırısını üstüne çekmek ya da kitle
 * kontrolüyle yerinden oynatmak anlamsız (ve istismar edilebilir: bedeni rakip kulesine itmek). Saldırmaz, yetenek kullanmaz.
 * <p>Takımının görüş kaynağıdır (LoL'de kopan şampiyon da görür) ve rakip için sise tabidir ({@link Sis}). Oyuncu geri
 * gelince bedenin yerinde (üsse vardıysa üste) devam eder ({@link YenidenBaglanma}: can oranı, HUD vb. korunur); beden
 * kalkar. Maç başı/sonu ve sunucu duruşunda bütün bedenler silinir (sıfırlama defteri).
 * <p>Yürüme: Vadi'nin kaba yol ağında ({@link YolAgi}) üsse rota, yoksa düz çizgi; şampiyonun hareket hızıyla. Beden yapay
 * zekâsız bir varlık: konumu her tick yazılır, zemin bloğa bakılarak izlenir (1 blok çıkış, birkaç blok iniş; üs geçidinin
 * camı gibi aşılamayan yerde aynı yükseklikte geçer). Bulunduğu yığın ender incisi bileti gibi yüklü tutulur: oyuncu
 * kalmasa da yürür.
 */
public class DusenBeden extends Mannequin {
	/** Kopan oyuncu → bedenin durumu (varlık yığınla birlikte kalksa da kayıt sürer, beden yeniden konur). */
	private static final Map<UUID, Kayit> KAYITLAR = new HashMap<>();

	private static final class Kayit {
		final UUID sahip;
		final GameProfile profil;
		final String takim;
		/** Blok / tick (şampiyonun çıkıştaki LoL hareket hızı). */
		final double hiz;
		ResourceKey<Level> boyut;
		Vec3 konum;
		float yaw;
		DusenBeden beden;
		List<Vec3> yol;
		int indeks;
		boolean vardi;
		int ilerlemesiz;

		Kayit(UUID sahip, GameProfile profil, String takim, double hiz) {
			this.sahip = sahip;
			this.profil = profil;
			this.takim = takim;
			this.hiz = hiz;
		}
	}

	private String takim;

	private DusenBeden(Level level) {
		super(level);
		setNoGravity(true); // konumu tick'te yazılır (zemin izlenir); vanilya fiziği karışmasın
	}

	/** Bedenin takımı (sis, görüş). */
	public String takim() {
		return takim;
	}

	// --- Oyuncu çıkınca / gelince ----------------------------------------------------------------------------

	/** {@link YenidenBaglanma}: maçtaki canlı katılımcının bağlantısı koptu (oyuncu henüz dünyada). Yalnız sunucu iş parçacığı. */
	static void birak(ServerPlayer p) {
		if (p instanceof FakePlayer || Mac.asama() != Mac.Asama.OYUN || !Mac.katilimciMi(p) || Mac.oluMu(p) || p.isSpectator()) return;
		String takim = Mac.katilimciTakimi(p);
		if (takim == null || !(p.level() instanceof ServerLevel level)) return;
		PlayerState ps = AbilityManager.durum(p);
		double hiz = ps != null && ps.statlar != null ? LolVeri.blok(ps.statlar.hareketHizi()) / 20.0 : p.getSpeed();
		Kayit k = new Kayit(p.getUUID(), p.getGameProfile(), takim, hiz);
		k.boyut = level.dimension();
		k.konum = p.position();
		k.yaw = p.getYRot();
		kaldir(KAYITLAR.put(p.getUUID(), k));
		koy(level, k);
	}

	/** Bedenin yeri (oyuncu geri gelince oraya konur). */
	public record Yer(ResourceKey<Level> boyut, Vec3 konum, float yaw) {}

	/** {@link YenidenBaglanma}: oyuncu geri geldi; bedeni kalkar. @return bedenin yeri, beden yoksa null */
	static Yer geldi(UUID oyuncu) {
		Kayit k = KAYITLAR.remove(oyuncu);
		if (k == null) return null;
		kaldir(k);
		return new Yer(k.boyut, k.konum, k.yaw);
	}

	/** Testler: bu oyuncunun bedeni (yoksa ya da yığını yüklü değilse null). */
	public static DusenBeden bedeni(UUID oyuncu) {
		Kayit k = KAYITLAR.get(oyuncu);
		return k == null || k.beden == null || k.beden.isRemoved() ? null : k.beden;
	}

	/** Testler: beden üsse vardı mı? */
	public static boolean vardiMi(UUID oyuncu) {
		Kayit k = KAYITLAR.get(oyuncu);
		return k != null && k.vardi;
	}

	/** Sis: rakipten gizlenebilecek / takımına görüş veren bedenler. */
	static List<DusenBeden> canli() {
		List<DusenBeden> l = new ArrayList<>();
		for (Kayit k : KAYITLAR.values()) if (k.beden != null && !k.beden.isRemoved()) l.add(k.beden);
		return l;
	}

	private static void koy(ServerLevel level, Kayit k) {
		DusenBeden b = new DusenBeden(level);
		b.takim = k.takim;
		// Ad etiketinin altındaki manken yazısı yerine "Bağlantı koptu" (Mannequin bunu yalnız kayıt verisinden okur)
		CompoundTag t = new CompoundTag();
		t.store("description", ComponentSerialization.CODEC, Component.translatable("sampiyonlar.mac.beden_aciklama"));
		b.readAdditionalSaveData(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), t));
		b.applyImplicitComponent(DataComponents.PROFILE, ResolvableProfile.createResolved(k.profil)); // oyuncunun kostümü
		b.setCustomName(Component.literal(k.profil.name()));
		b.setCustomNameVisible(true);
		b.snapTo(k.konum.x, k.konum.y, k.konum.z, k.yaw, 0);
		b.setYHeadRot(k.yaw);
		b.setYBodyRot(k.yaw);
		Dokunulmazlik.ver(b, 10);
		level.addFreshEntity(b);
		level.getServer().getScoreboard().addPlayerToTeam(b.getScoreboardName(), Takimlar.takim(level.getServer().getScoreboard(), k.takim));
		k.beden = b;
		bilet(level, k);
	}

	private static void kaldir(Kayit k) {
		if (k == null || k.beden == null) return;
		DusenBeden b = k.beden;
		k.beden = null;
		if (b.level().getServer() != null) b.level().getServer().getScoreboard().removePlayerFromTeam(b.getScoreboardName());
		b.discard();
	}

	/** Bedenin yığını oyuncu olmasa da işlesin (ender incisi bileti: 2 yığın yarıçap, 40 tick, boyut da etkin kalır). */
	private static void bilet(ServerLevel level, Kayit k) {
		ServerPlayer.placeEnderPearlTicket(level, ChunkPos.containing(BlockPos.containing(k.konum)));
	}

	// --- Yürüme ------------------------------------------------------------------------------------------------

	/** Maç tiki (OYUN): bedenler üsse yürür. */
	static void tick(MinecraftServer server) {
		if (KAYITLAR.isEmpty()) return;
		VadiNoktalari n = VadiNoktalari.get(server);
		for (Kayit k : KAYITLAR.values()) {
			ServerLevel level = server.getLevel(k.boyut);
			if (level == null) continue;
			if (k.beden == null || k.beden.isRemoved()) koy(level, k); // yığınıyla kalktıysa son yerine yeniden
			Dokunulmazlik.ver(k.beden, 10);
			if (level.getGameTime() % 20 == 0) bilet(level, k);
			if (k.vardi || !n.hazir()) continue;
			VadiNoktalari.Us us = n.us(k.takim);
			// Aynı takımın bedenleri üst üste durmasın: üs çevresinde küçük dağılım (doğma gibi)
			double a = (k.sahip.hashCode() & 7) * Math.PI / 4;
			Vec3 hedef = new Vec3(us.x + Math.cos(a) * 1.5, us.y, us.z + Math.sin(a) * 1.5);
			yuru(level, k, hedef);
		}
	}

	private static void yuru(ServerLevel level, Kayit k, Vec3 hedef) {
		if (k.yol == null) {
			YolAgi ag = YolAgi.get(level);
			List<Vec3> rota = ag == null ? null : ag.rota(k.konum, hedef);
			k.yol = rota != null ? new ArrayList<>(rota) : new ArrayList<>(List.of(hedef));
			k.yol.set(k.yol.size() - 1, hedef);
			// Rotanın ilk noktası bedenin durduğu düğümün merkezi: bedenin gerisinde kalabilir (düğüm aralığı kadar; beden önce
			// geri yürüyüp sonra üsse dönüyordu). Sonraki noktaya düz yürünebiliyorsa atlanır (botların köşe kesmesi gibi).
			if (rota != null && k.yol.size() >= 2 && ag.duz(k.konum.x, k.konum.z, k.yol.get(1).x, k.yol.get(1).z)) k.yol.remove(0);
			k.indeks = 0;
		}
		double kalan = k.hiz;
		Vec3 p = k.konum;
		while (kalan > 1.0E-6 && k.indeks < k.yol.size()) {
			Vec3 w = k.yol.get(k.indeks);
			double dx = w.x - p.x, dz = w.z - p.z, d = Math.sqrt(dx * dx + dz * dz);
			if (d <= kalan) {
				p = new Vec3(w.x, p.y, w.z);
				kalan -= d;
				k.indeks++;
				continue;
			}
			p = new Vec3(p.x + dx / d * kalan, p.y, p.z + dz / d * kalan);
			k.yaw = (float) (Math.atan2(dz, dx) * 180 / Math.PI) - 90;
			kalan = 0;
		}
		p = new Vec3(p.x, zemin(level, p, k.konum.y), p.z);
		// Vardı: yolda aşamadığı basamağın içinden geçmiş olabilir; durduğu yer oyuncu kutusuyla güvenli yükseklik (G3-8)
		if (k.indeks >= k.yol.size()) p = new Vec3(p.x, VadiNoktalari.oyuncuY(level, p.x, p.y, p.z), p.z);
		double ilerleme = Math.hypot(p.x - k.konum.x, p.z - k.konum.z);
		k.konum = p;
		if (k.indeks >= k.yol.size()) k.vardi = true;
		else if (ilerleme < k.hiz * 0.1 && ++k.ilerlemesiz > 40) {
			// Rota tükenmeden durduysa (olmamalı): düz çizgiye geç
			k.yol = new ArrayList<>(List.of(hedef));
			k.indeks = 0;
			k.ilerlemesiz = 0;
		}
		DusenBeden b = k.beden;
		b.setPos(p.x, p.y, p.z);
		b.setYRot(k.yaw);
		b.setYHeadRot(k.yaw);
		b.setYBodyRot(k.yaw);
	}

	/**
	 * Bu (x, z)'de durulacak yükseklik: önce aynı seviye, sonra bir basamak yukarı, sonra dört bloğa kadar aşağı (ayak ve
	 * baş hizası boş, altı dolu). Hiçbiri değilse (üs geçidinin camı, ağaç gövdesi) aynı yükseklikte geçer.
	 */
	private static double zemin(ServerLevel level, Vec3 p, double y) {
		int bx = (int) Math.floor(p.x), bz = (int) Math.floor(p.z), by = (int) Math.floor(y + 1.0E-3);
		for (int dy : new int[] {0, 1, -1, -2, -3, -4}) {
			if (durulur(level, bx, by + dy, bz)) return by + dy;
		}
		return y;
	}

	private static boolean durulur(ServerLevel level, int x, int y, int z) {
		BlockPos ayak = new BlockPos(x, y, z), bas = ayak.above(), alt = ayak.below();
		return level.getBlockState(ayak).getCollisionShape(level, ayak).isEmpty()
				&& level.getBlockState(bas).getCollisionShape(level, bas).isEmpty()
				&& !level.getBlockState(alt).getCollisionShape(level, alt).isEmpty();
	}

	// --- Varlık ------------------------------------------------------------------------------------------------

	/** Hasar almaz (yalnız /kill gibi her şeyi aşan kaynaklar). */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource kaynak, float hasar) {
		return kaynak.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurtServer(level, kaynak, hasar);
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public void push(Entity e) {}

	@Override
	protected void pushEntities() {}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	/** Maç başı/sonu ve sunucu duruşu: bütün bedenler kalkar. */
	private static void hepsiniKaldir() {
		for (Kayit k : KAYITLAR.values()) kaldir(k);
		KAYITLAR.clear();
	}

	static { MacDurumu.kaydet("DusenBeden", DusenBeden::hepsiniKaldir); } // sıfırlama defteri
}
