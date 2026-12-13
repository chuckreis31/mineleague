package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Gorsel;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.ModelAnimasyon;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.network.GeriCagirDurumPayload;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * Geri çağırma (LoL "Recall", B tuşu): 8 sn kanal, sonra üsteki fıskiyeye ışınlanma. Hareket etmek, hasar almak, yetenek
 * ya da normal vuruş kullanmak, sersemlemek/havaya kalkmak kanalı keser. Sadece maçta. Süre json {@code geriCagirma.sure}.
 */
public final class GeriCagir {
	/** Kanal bu kadar yatay kaymayla bozulur (blok; LoL'de herhangi bir hareket emri). */

	private record Kanal(int baslangic, Vec3 konum, int sure) {}

	private static final Map<UUID, Kanal> KANALLAR = new HashMap<>();

	private GeriCagir() {}

	public static int sureTick() {
		return (int) Math.round(LolVeri.geriCagirma().get("sure").getAsDouble() * 20);
	}

	/** Bu oyuncu için kanal süresi: Baron Eli varken yarısı, Orta rol göreviyle 4 sn Güçlendirilmiş Geri Çağırma. */
	public static int sureTick(ServerPlayer p) {
		double c = Epikler.baronEli(p) ? LolVeri.epik().getAsJsonObject("baron").getAsJsonObject("el").get("geriCagirmaCarpani").getAsDouble() : 1;
		return RolGorevi.geriCagirSureTick(p, (int) Math.round(sureTick() * c));
	}

	public static boolean kanalda(ServerPlayer p) {
		return KANALLAR.containsKey(p.getUUID());
	}

	/** Bu maçta geri çağırma kapalı mı ({@code geriCagirma.kapali}; ARAM katmanı)? */
	public static boolean kapali() {
		return LolVeri.geriCagirma().has("kapali") && LolVeri.geriCagirma().get("kapali").getAsBoolean();
	}

	/** B tuşu. */
	public static void baslat(ServerPlayer p) {
		if (Mac.asama() != Mac.Asama.OYUN || !Mac.katilimciMi(p) || Mac.oluMu(p) || !p.isAlive() || p.isSpectator()) {
			p.sendOverlayMessage(Component.translatable("sampiyonlar.geri_cagir.sadece_macta"));
			return;
		}
		if (kapali()) {
			p.sendOverlayMessage(Component.translatable("sampiyonlar.aram.geri_cagirma_yok")); // ARAM: geri çağırma çalışmaz
			return;
		}
		PlayerState s = AbilityManager.durum(p);
		if (s == null || s.statlar == null || kanalda(p)) return;
		if (KitleKontrol.sersemMi(p) || KitleKontrol.havadaMi(p)) return;
		int sure = sureTick(p);
		KANALLAR.put(p.getUUID(), new Kanal(Mac.oyunSuresi(), p.position(), sure));
		gonder(p, sure, sure);
		ModelAnimasyon.yayinla(p, ModelAnimasyon.GERI_CAGIRMA, sure); // 3B model: kanal klibi
		ses(p, SoundEvents.BEACON_ACTIVATE, 0.6F, 1.4F);
	}

	/** Kanalı keser (hasar, yetenek, vuruş, hareket). */
	public static void iptal(ServerPlayer p, String sebep) {
		if (KANALLAR.remove(p.getUUID()) == null) return;
		gonder(p, 0);
		ModelAnimasyon.dur(p, ModelAnimasyon.GERI_CAGIRMA);
		p.sendOverlayMessage(kesildi(sebep));
		ses(p, SoundEvents.BEACON_DEACTIVATE, 0.5F, 1.6F);
	}

	/** "Geri çağırma kesildi (sebep)"; bilinen sebepler oyuncunun dilinde (sampiyonlar.geri_cagir.sebep.*). */
	private static Component kesildi(String sebep) {
		String anahtar = switch (sebep) {
			case "yetenek" -> "yetenek";
			case "hasar" -> "hasar";
			case "büyü" -> "buyu";
			case "eşya" -> "esya";
			case "totem" -> "totem";
			case "saldırı" -> "saldiri";
			case "hareket" -> "hareket";
			case "kitle kontrol" -> "kitle_kontrol";
			case "Parçalanan Göz" -> "gozcu_gozu";
			default -> null;
		};
		Object s = anahtar == null ? sebep : Component.translatable("sampiyonlar.geri_cagir.sebep." + anahtar);
		return Component.translatable("sampiyonlar.geri_cagir.kesildi", s).withStyle(ChatFormatting.GRAY);
	}

	public static void sifirla(MinecraftServer server) {
		for (UUID u : KANALLAR.keySet()) {
			ServerPlayer p = server.getPlayerList().getPlayer(u);
			if (p != null) {
				gonder(p, 0);
				ModelAnimasyon.dur(p, ModelAnimasyon.GERI_CAGIRMA);
			}
		}
		KANALLAR.clear();
	}

	/** Mac.oyunTick çağırır. */
	public static void tick(MinecraftServer server) {
		int simdi = Mac.oyunSuresi();
		for (Iterator<Map.Entry<UUID, Kanal>> it = KANALLAR.entrySet().iterator(); it.hasNext();) {
			Map.Entry<UUID, Kanal> en = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
			Kanal k = en.getValue();
			if (p == null || !p.isAlive() || p.isSpectator() || Mac.oluMu(p)) {
				it.remove();
				if (p != null) {
					gonder(p, 0);
					ModelAnimasyon.dur(p, ModelAnimasyon.GERI_CAGIRMA);
				}
				continue;
			}
			double dx = p.getX() - k.konum().x, dz = p.getZ() - k.konum().z;
			double tolerans = LolVeri.geriCagirma().get("mcHareketToleransi").getAsDouble(); // MC: itilme/titreme payı
			String sebep = dx * dx + dz * dz > tolerans * tolerans ? "hareket"
					: KitleKontrol.sersemMi(p) || KitleKontrol.havadaMi(p) ? "kitle kontrol" : null;
			if (sebep != null) {
				it.remove();
				gonder(p, 0);
				ModelAnimasyon.dur(p, ModelAnimasyon.GERI_CAGIRMA);
				p.sendOverlayMessage(kesildi(sebep));
				continue;
			}
			int gecen = simdi - k.baslangic(), toplam = k.sure();
			ServerLevel level = p.level();
			if (gecen % 5 == 0) {
				double oran = Math.min(1, gecen / (double) toplam);
				// Halka bakana göre renkli (kendi takımın mavi, rakip kırmızı); görünmez/sisteki/çalıdaki şampiyonun halkası
				// o izleyene hiç gitmez (görünür olunca yeniden gelir): izleyen başına gönderilir
				String takim = Takimlar.takimi(p);
				for (ServerPlayer v : izleyenler(p)) {
					DustParticleOptions renk = new DustParticleOptions(Takimlar.dostGorur(v, takim == null ? Takimlar.MAVI : takim) ? 0x5AA0FF : 0xFF5A5A, 1.2F);
					DustParticleOptions beyaz = new DustParticleOptions(0xFFFFFF, 0.9F);
					for (int i = 0; i < 20; i++) {
						double a = i * Math.PI * 2 / 20;
						level.sendParticles(v, renk, false, false, p.getX() + Math.cos(a) * 1.2, p.getY() + 0.1, p.getZ() + Math.sin(a) * 1.2, 1, 0, 0, 0, 0);
					}
					for (int i = 0; i < 14; i++) {
						double a = i * Math.PI * 2 / 14;
						level.sendParticles(v, beyaz, false, false, p.getX() + Math.cos(a) * 0.9, p.getY() + 0.1 + 2.0 * oran, p.getZ() + Math.sin(a) * 0.9, 1, 0, 0, 0, 0);
					}
				}
			}
			if (gecen >= toplam) {
				it.remove();
				gonder(p, 0);
				ModelAnimasyon.dur(p, ModelAnimasyon.GERI_CAGIRMA);
				for (ServerPlayer v : izleyenler(p)) level.sendParticles(v, ParticleTypes.END_ROD, false, false, p.getX(), p.getY() + 1, p.getZ(), 30, 0.4, 0.8, 0.4, 0.05);
				ses(p, SoundEvents.PLAYER_TELEPORT, 0.8F, 1.0F);
				RolGorevi.geriCagirTamamlandi(p);
				PlayerState gs = AbilityManager.durum(p);
				if (gs != null) gs.sampiyon.geriCagirildi(p, gs);
				Mac.usseIsinla(p);
				p.sendOverlayMessage(Component.translatable("sampiyonlar.geri_cagir.donuldu").withStyle(ChatFormatting.AQUA));
			}
		}
	}

	/** Efekt/ses menzili (blok): vanilla parçacık menzili. */
	private static final double MENZIL = 32;

	/**
	 * Geri çağıran şampiyonun halkasını/sesini görmesi gereken oyuncular: kendisi ve yakındaki, onu gören izleyenler
	 * ({@link Sis#izleyenAlir(ServerPlayer, net.minecraft.world.entity.Entity)}: görünmez, sisteki, çalıdaki rakip görmez;
	 * kendi takımı her zaman görür). Botlar hariç.
	 */
	public static java.util.List<ServerPlayer> izleyenler(ServerPlayer p) {
		java.util.List<ServerPlayer> l = new java.util.ArrayList<>();
		for (ServerPlayer v : p.level().players()) {
			if (v instanceof net.fabricmc.fabric.api.entity.FakePlayer) continue;
			if (v != p && (v.distanceToSqr(p) > MENZIL * MENZIL || !Sis.izleyenAlir(v, p) || !Sis.izleyenAlir(v, p.position()))) continue;
			l.add(v);
		}
		return l;
	}

	/** Şampiyonun yerinde çalan geri çağırma sesi, yalnız onu görebilenlere. */
	private static void ses(ServerPlayer p, net.minecraft.sounds.SoundEvent ses, float duzey, float perde) {
		for (ServerPlayer v : izleyenler(p)) {
			if (v.connection == null) continue;
			v.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
					net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(ses), SoundSource.PLAYERS,
					p.getX(), p.getY(), p.getZ(), Sesler.duzey(p.level(), duzey), perde, p.getRandom().nextLong()));
		}
	}

	private static void gonder(ServerPlayer p, int kalan) {
		gonder(p, kalan, sureTick());
	}

	private static void gonder(ServerPlayer p, int kalan, int toplam) {
		if (ServerPlayNetworking.canSend(p, GeriCagirDurumPayload.TYPE)) ServerPlayNetworking.send(p, new GeriCagirDurumPayload(kalan, toplam));
	}

	static { MacDurumu.kaydet("GeriCagir", MacDurumu.DUNYA, null, b -> sifirla(b.server()), b -> sifirla(b.server())); } // sıfırlama defteri
}
