package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.network.MacSonuPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * LoL tarzı maç sonu ekranı: maç boyunca istatistik sayaçları ({@link Mac.Istatistik} + takım toplamları) ve maç bitince
 * ({@link Mac#bitir}: Nexus ya da teslim) herkese giden {@link MacSonuPayload}. Son tablo saklanır; {@code /sampiyon sonuc}
 * yeniden yollar (maç sonrası lobide de).
 * <p>
 * Sayaç kancaları: {@code Hasar.ver/birimden} (verilen / alınan hasar), {@code Destek} ve can çalma (iyileştirme + kalkan),
 * {@code Totemler} (totem), {@code Yapilar} (kule / inhibitör), {@code Epikler} (ejder / Baron).
 */
public final class MacSonu {
	/** Takım toplamları: [0] mavi, [1] kırmızı. */
	private static final int[] KULE = new int[2], INHIBITOR = new int[2], EJDER = new int[2], BARON = new int[2];

	/** Okuma (Ar-Ge 23 A10, Tab başlığı): takımın bu maçta yıktığı kule sayısı (herkese açık bilgi). */
	public static int kule(String takim) {
		return KULE[indeks(takim)];
	}
	/** Son maçın tablosu (maç sıfırlanınca da kalır). */
	private static MacSonuPayload son;

	private MacSonu() {}

	private static int indeks(String takim) {
		return Takimlar.KIRMIZI.equals(takim) ? 1 : 0;
	}

	private static boolean oyunda() {
		return Mac.asama() == Mac.Asama.OYUN;
	}

	/** Yeni maç: takım toplamları sıfırlanır (oyuncu sayaçları {@link Mac.Istatistik} ile gelir). */
	static void sayaclariSifirla() {
		for (int[] a : new int[][] {KULE, INHIBITOR, EJDER, BARON}) java.util.Arrays.fill(a, 0);
		MacKaydi.sifirla();
	}

	// --- Sayaçlar --------------------------------------------------------------------------------

	/** Hasar boru hattı: {@code kaynak} {@code hedef}e {@code kayip} (hedefin ölçeğinde, kalkan dahil) verdi. */
	public static void hasar(ServerPlayer kaynak, LivingEntity hedef, float kayip) {
		if (!oyunda() || kayip <= 0 || kaynak == hedef) return;
		if (hedef instanceof ServerPlayer hp) alinan(hp, kayip);
		if (!(hedef instanceof ServerPlayer || hedef instanceof Kukla) || kaynak.isAlliedTo(hedef)) return;
		Mac.Istatistik s = Mac.istatistik(kaynak);
		if (s != null) s.sampiyonHasari += kayip;
	}

	/** Bir maç oyuncusunun aldığı hasar (şampiyondan, birimden, yapıdan). */
	public static void alinan(LivingEntity hedef, float kayip) {
		if (!oyunda() || kayip <= 0 || !(hedef instanceof ServerPlayer p)) return;
		Mac.Istatistik s = Mac.istatistik(p);
		if (s != null) s.alinanHasar += kayip;
	}

	/**
	 * İyileştirme ya da kalkan: {@code verici} (null ise alan kendisi) takımdaki bir şampiyona {@code miktar} verdi.
	 * Minyon, canavar ve rakibe giden sayılmaz.
	 */
	public static void iyilestirme(ServerPlayer verici, LivingEntity alan, double miktar) {
		if (!oyunda() || miktar <= 0 || !(alan instanceof ServerPlayer ap)) return;
		ServerPlayer v = verici != null ? verici : ap;
		Mac.Istatistik s = Mac.istatistik(v), a = Mac.istatistik(ap);
		if (s == null || a == null || !s.takim.equals(a.takim)) return;
		s.iyilestirme += miktar;
	}

	public static void totemKoyuldu(ServerPlayer p) {
		Mac.Istatistik s = oyunda() ? Mac.istatistik(p) : null;
		if (s != null) s.totemKoyulan++;
	}

	public static void totemKirildi(ServerPlayer p) {
		Mac.Istatistik s = oyunda() && p != null ? Mac.istatistik(p) : null;
		if (s != null) s.totemKirilan++;
	}

	/** Yapı yıkıldı: {@code kiranTakim} için kule ya da inhibitör sayılır. */
	public static void yapiYikildi(String kiranTakim, boolean inhibitor) {
		if (!oyunda()) return;
		(inhibitor ? INHIBITOR : KULE)[indeks(kiranTakim)]++;
	}

	/** Yapı yıkıldı: sayaç + maç kaydının zaman çizelgesi ({@link MacKaydi}). */
	static void yapiYikildi(String kiranTakim, VadiYapisi y, ServerPlayer kiran) {
		if (!oyunda()) return;
		yapiYikildi(kiranTakim, y.tur() == VadiYapisi.Tur.INHIBITOR);
		MacKaydi.yapi(kiranTakim, y, kiran);
	}

	/** Epik canavar öldü: sayaç (ejder/Baron) + maç kaydının zaman çizelgesi (her epik tür). */
	static void epik(String takim, EpikCanavar c, ServerPlayer olduren) {
		if (!oyunda()) return;
		if (takim != null) epik(takim, c.baron()); // önceki davranış aynen
		MacKaydi.epik(takim, c.tur(), olduren);
	}

	/** Epik canavar öldü: öldüren şampiyonun takımına ejder (Kadim dahil) ya da Baron. */
	public static void epik(String takim, boolean baron) {
		if (!oyunda() || takim == null) return;
		(baron ? BARON : EJDER)[indeks(takim)]++;
	}

	// --- Tablo -------------------------------------------------------------------------------------

	/** Şu anki maçın tablosu. */
	public static MacSonuPayload tablo(MinecraftServer server) {
		List<MacSonuPayload.Satir> satirlar = new ArrayList<>();
		int[] oldurme = new int[2];
		for (Map.Entry<UUID, Mac.Istatistik> en : Mac.istatistikGirdileri()) {
			Mac.Istatistik s = en.getValue();
			ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
			String sampiyon = p == null ? "" : String.valueOf(p.getAttached(Sampiyonlar.SECILI_SAMPIYON) == null ? "" : p.getAttached(Sampiyonlar.SECILI_SAMPIYON));
			if (p != null) {
				PlayerState ps = AbilityManager.durum(p);
				if (ps != null && ps.statlar != null) s.seviye = ps.statlar.seviye;
			}
			int t = indeks(s.takim);
			oldurme[t] += s.oldurme;
			satirlar.add(new MacSonuPayload.Satir(s.ad, t, sampiyon, s.seviye, s.oldurme, s.olum, s.asist, s.minyon, s.altin,
					Dukkan.ikonlar(s.esyalar), (int) Math.round(s.sampiyonHasari), (int) Math.round(s.alinanHasar),
					(int) Math.round(s.iyilestirme), s.totemKoyulan, s.totemKirilan));
		}
		MacSonuPayload.Takim[] takim = new MacSonuPayload.Takim[2];
		for (int i = 0; i < 2; i++) takim[i] = new MacSonuPayload.Takim(oldurme[i], KULE[i], INHIBITOR[i], EJDER[i], BARON[i]);
		String k = Mac.kazanan();
		return new MacSonuPayload(Mac.oyunSuresi() / 20, k == null ? -1 : indeks(k), takim[0], takim[1], satirlar);
	}

	/** Maç bitti: tabloyu sakla, maçtaki herkese (ve izleyenlere) aç. */
	static void bitti(MinecraftServer server) {
		son = tablo(server);
		MacKaydi.bitti(server); // dengeleme için dünya klasörüne JSON (+ açıksa anonim uzak gönderim)
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!Mac.macIlgilisi(p)) continue; // kadro + maçın dünyasındaki izleyiciler (U5)
			gonder(p);
			Geribildirim.davetEt(p); // sohbete bir kez tıklanır "Geri bildirim ver" (ekranı kapatan da ulaşsın; pencere kendiliğinden açılmaz)
		}
	}

	/** Son maçın tablosu (yoksa null). */
	public static MacSonuPayload son() {
		return son;
	}

	/** Son maç tablosunu bu oyuncuya yeniden yollar. @return yollandı mı (maç oynanmadıysa false) */
	public static boolean gonder(ServerPlayer p) {
		if (son == null || !ServerPlayNetworking.canSend(p, MacSonuPayload.TYPE)) return false;
		ServerPlayNetworking.send(p, son);
		return true;
	}

	static { MacDurumu.kaydet("MacSonu", null, b -> sayaclariSifirla(), b -> { sayaclariSifirla(); son = null; }); } // sıfırlama defteri: + MacKaydi; son tablo maç sonundan sonra da açılabilsin, dünya değişince gitsin
}
