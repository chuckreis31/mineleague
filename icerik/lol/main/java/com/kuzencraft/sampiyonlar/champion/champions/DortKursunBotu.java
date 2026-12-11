package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.mac.BotBaglami;
import com.kuzencraft.sampiyonlar.mac.BotKurali;
import com.kuzencraft.sampiyonlar.mac.Cali;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Dört Kurşun'un bot kuralı (Parti 17; ayarlar {@code botlar.json → ozel}):
 * <ul>
 *   <li><b>Büyük Final</b> yalnız görünen, menzilin içindeki rakip şampiyona ve yakında başka rakip yokken başlar
 *       (10 sn yerinde kanal); kanalda koninin içindeki rakibe (eksik canı en çok olana) nişan alıp tekrar basar; koni
 *       içinde rakip kalmayınca bir süre sonra kanalı keser.</li>
 *   <li><b>Uzak Hüküm</b> yalnız işaretli (son 4 sn'de bu takımdan hasar yemiş ya da tuzağa basmış) şampiyona.</li>
 *   <li><b>Sahne Kapanı</b> hedefe atılmaz: kaçarken ya da çalıdayken yaklaşan rakibin önüne (yoluna) konur.</li>
 * </ul>
 */
public final class DortKursunBotu implements BotKurali {
	private static final int HUKUM = 1, KAPAN = 2, FINAL = 3;
	/** Kanalda koni içinde hedefsiz geçen tick. */
	private int kanalBos;
	/** Testler: kanalda hedefe nişanlı atılan kurşun ve konan tuzak sayısı. */
	public int finalAtis, tuzakSayisi;

	private static boolean sampiyon(LivingEntity e) {
		return e instanceof ServerPlayer || e instanceof com.kuzencraft.sampiyonlar.champion.Kukla;
	}

	@Override
	public boolean yetenekOnay(BotBaglami b, int slot, LivingEntity hedef) {
		ServerPlayer bot = b.bot();
		return switch (slot) {
			case HUKUM -> hedef != null && sampiyon(hedef) && DortKursun.isaretliMi(bot, hedef);
			case KAPAN -> false; // karar() koyar (hedefin üstüne değil, yoluna)
			case FINAL -> ultiUygun(b, hedef);
			default -> true;
		};
	}

	/** Ulti: görünen rakip şampiyon menzilin {@code ultiMenzil} oranı içinde, çevrede başka rakip yok, kanal yok. */
	private static boolean ultiUygun(BotBaglami b, LivingEntity hedef) {
		PlayerState ps = b.ps();
		if (hedef == null || !b.gorunenRakipSampiyon(hedef) || DortKursun.finalSuruyor(ps)) return false;
		double menzil = Math.min(ps.blok(FINAL, "menzil"), 30);
		if (b.kenarMesafe(hedef) > menzil * BotBaglami.ozelAyar("ultiMenzil")) return false;
		double guvenli = BotBaglami.ozelAyar("ultiGuvenli");
		for (LivingEntity e : b.rakipSampiyonlar(b.bot().position(), guvenli)) if (e != hedef) return false;
		return true;
	}

	/** Kanalda: koni içindeki rakibe nişan al ve tekrar bas. */
	@Override
	public boolean kanalda(BotBaglami b) {
		PlayerState ps = b.ps();
		ServerPlayer bot = b.bot();
		if (ps == null || !(ps.sampiyon instanceof DortKursun) || !DortKursun.finalSuruyor(ps)) {
			kanalBos = 0;
			return false;
		}
		Vec3 kilit = DortKursun.finalYonu(ps);
		LivingEntity hedef = konideRakip(b, ps, kilit);
		if (hedef != null) {
			kanalBos = 0;
			b.bak(hedef, false);
			if (DortKursun.finalHazir(bot, ps)) {
				b.tekrarBas(FINAL);
				finalAtis++;
			}
		} else {
			b.yoneBak(kilit);
			if (++kanalBos > BotBaglami.ozelAyar("kanalBos")) {
				Kanal.kes(bot); // koni boş: kanalı bırak (kurşunlar boşa gitmesin, bot yeniden hareket etsin)
				kanalBos = 0;
			}
		}
		b.dur();
		return true;
	}

	/** Kilitli koninin içindeki görünen rakip şampiyonlardan eksik canı en çok olan (eşitse en yakın). */
	private static LivingEntity konideRakip(BotBaglami b, PlayerState ps, Vec3 kilit) {
		ServerPlayer bot = b.bot();
		double menzil = Math.min(ps.blok(FINAL, "menzil"), 30);
		double yarim = DortKursun.finalYarimAci(ps);
		LivingEntity en = null;
		double enPuan = Double.MAX_VALUE;
		for (LivingEntity e : b.rakipSampiyonlar(bot.position(), menzil)) {
			Vec3 d = new Vec3(e.getX() - bot.getX(), 0, e.getZ() - bot.getZ());
			if (d.lengthSqr() < 1.0E-6) continue;
			double cos = d.normalize().dot(kilit);
			if (Math.acos(Math.max(-1, Math.min(1, cos))) > yarim) continue;
			double puan = e.getHealth() / Math.max(1, e.getMaxHealth()) * 100 + d.length() * 0.01;
			if (puan < enPuan) {
				enPuan = puan;
				en = e;
			}
		}
		return en;
	}

	/** Tuzak: kaçarken ya da çalıdayken, menzildeki en yakın rakibin yoluna. */
	@Override
	public void karar(BotBaglami b) {
		PlayerState ps = b.ps();
		ServerPlayer bot = b.bot();
		if (ps == null || DortKursun.finalSuruyor(ps) || DortKursun.tuzakSarj(ps) <= 0 || !b.hazir(KAPAN)) return;
		if (!b.geriCekiliyor() && !Cali.icinde(bot)) return;
		LivingEntity rakip = null;
		double en = Double.MAX_VALUE;
		for (LivingEntity e : b.rakipSampiyonlar(bot.position(), BotBaglami.ozelAyar("tuzakMenzil"))) {
			double d = e.distanceToSqr(bot);
			if (d < en) {
				en = d;
				rakip = e;
			}
		}
		if (rakip == null) return;
		tuzakKoy(b, ps, rakip);
	}

	/** Tuzağı bot ile {@code rakip} arasına koyar (rakibe mesafenin {@code tuzakOran}'ı, en az {@code tuzakEnAz}, menzili aşmadan). */
	public boolean tuzakKoy(BotBaglami b, PlayerState ps, LivingEntity rakip) {
		ServerPlayer bot = b.bot();
		Vec3 fark = new Vec3(rakip.getX() - bot.getX(), 0, rakip.getZ() - bot.getZ());
		double d = fark.length();
		if (d < 1.0E-3) return false;
		double uzak = Math.min(ps.blok(KAPAN, "menzil") - 1, Math.max(BotBaglami.ozelAyar("tuzakEnAz"), d * BotBaglami.ozelAyar("tuzakOran")));
		Vec3 yon = fark.normalize();
		b.yereBak(bot.position().add(yon.scale(uzak)));
		if (b.kullan(KAPAN, yon)) {
			tuzakSayisi++;
			return true;
		}
		return false;
	}
}
