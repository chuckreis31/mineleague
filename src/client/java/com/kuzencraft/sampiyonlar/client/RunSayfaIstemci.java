package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.network.RunSayfaIslemPayload;
import com.kuzencraft.sampiyonlar.network.RunSayfaSonucPayload;
import com.kuzencraft.sampiyonlar.stat.RunSayfalari;
import com.kuzencraft.sampiyonlar.stat.Runler;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;

/**
 * İstemcide rün sayfaları: oyuncunun koleksiyonu (sunucudan eşitlenen {@link Sampiyonlar#RUN_SAYFALARI}), sayfa adları,
 * hedeflerin dizeleri, işlem gönderme ve son işlemin sonucu. Ekranlar: {@link RunSayfalariEkrani} (koleksiyon),
 * {@link RunSecimEkrani} (düzenleme), {@link RunSayfaListesi} (seçim ekranındaki açılır liste).
 * <p>Hedef: {@code "s:<no>"} oyuncu sayfası, {@code "h:<ad>"} hazır sayfa, {@code ""} şampiyona/role göre öneri.
 */
public final class RunSayfaIstemci {
	private RunSayfaIstemci() {}

	/** Bir seçenek: hedef, tür (0 oyuncu, 1 öneri, 2 hazır), görünen ad, dize (öneride o anki önerinin dizesi). */
	public record Secenek(String hedef, int tur, String ad, String dize) {
		public static final int OYUNCU = 0, ONERI = 1, HAZIR = 2;
	}

	/** Son işlemin sonucu (sunucudan): işlem adı, hata ("" = tamam), kaçıncı sonuç. */
	public static String sonIslem = "", sonHata = "";
	public static int sonucSayaci;

	public static void al(RunSayfaSonucPayload p) {
		Minecraft mc = Minecraft.getInstance();
		if (p.tur() == RunSayfaSonucPayload.AC) {
			if (!(mc.gui.screen() instanceof RunSayfalariEkrani)) mc.gui.setScreen(new RunSayfalariEkrani(null, sampiyon()));
			return;
		}
		sonIslem = p.islem();
		sonHata = p.hata();
		sonucSayaci++;
	}

	public static void sifirla() {
		sonIslem = "";
		sonHata = "";
	}

	// --- Okuma -------------------------------------------------------------------------------------------------

	public static RunSayfalari.Koleksiyon koleksiyon() {
		Minecraft mc = Minecraft.getInstance();
		RunSayfalari.Koleksiyon k = mc.player == null ? null : mc.player.getAttached(Sampiyonlar.RUN_SAYFALARI);
		return k == null ? RunSayfalari.Koleksiyon.BOS : k;
	}

	public static String sampiyon() {
		return SampiyonlarClient.durum.sampiyon();
	}

	public static String rol() {
		Minecraft mc = Minecraft.getInstance();
		String r = mc.player == null ? null : mc.player.getAttached(Sampiyonlar.ROL);
		return r == null ? "" : r;
	}

	/** Kayıtlı sayfanın görünen adı (boş ad = "Sayfa no"). */
	public static String ad(RunSayfalari.Kayit k) {
		return k.ad().isEmpty() ? I18n.get("sampiyonlar.run_sayfa.varsayilan_ad", k.no()) : k.ad();
	}

	public static String hazirAdi(String hazir) {
		return I18n.get("sampiyonlar.run_hazir." + hazir);
	}

	/** Hedefin görünen adı (öneri: "Önerilen: <hazır sayfa>"). */
	public static String hedefAdi(String hedef, String sampiyon) {
		if (hedef.startsWith("h:")) return hazirAdi(hedef.substring(2));
		if (hedef.startsWith("s:")) {
			RunSayfalari.Kayit k = koleksiyon().bul(hedef);
			if (k != null) return ad(k);
		}
		return I18n.get("sampiyonlar.run_sayfa.oneri_adi", hazirAdi(Runler.oneriAdi(sampiyon, rol())));
	}

	/** Hedefin dizesi (öneri: bu şampiyonun önerisi; yoksa null). */
	public static String hedefDizesi(String hedef, String sampiyon) {
		if (hedef.startsWith("h:")) return Runler.hazir(hedef.substring(2));
		if (hedef.startsWith("s:")) {
			RunSayfalari.Kayit k = koleksiyon().bul(hedef);
			return k == null ? null : k.dize();
		}
		return Runler.hazir(Runler.oneriAdi(sampiyon, rol()));
	}

	/** Seçim ekranındaki açılır liste: oyuncu sayfaları, öneri, hazır sayfalar (önerilen hazır sayfa en başta). */
	public static List<Secenek> secenekler(String sampiyon) {
		List<Secenek> l = new ArrayList<>();
		for (RunSayfalari.Kayit k : koleksiyon().sayfalar()) l.add(new Secenek(k.hedef(), Secenek.OYUNCU, ad(k), k.dize()));
		l.add(new Secenek("", Secenek.ONERI, hedefAdi("", sampiyon), hedefDizesi("", sampiyon)));
		for (String h : hazirSirali(sampiyon)) l.add(new Secenek("h:" + h, Secenek.HAZIR, hazirAdi(h), Runler.hazir(h)));
		return l;
	}

	/** Hazır sayfalar: önerilen en başta, sonra json sırası. */
	public static List<String> hazirSirali(String sampiyon) {
		List<String> l = new ArrayList<>(Runler.hazirAdlari());
		String o = Runler.oneriAdi(sampiyon, rol());
		if (l.remove(o)) l.add(0, o);
		return l;
	}

	public static boolean oneriMi(String hazir, String sampiyon) {
		return hazir.equals(Runler.oneriAdi(sampiyon, rol()));
	}

	/** Yeni sayfa için kullanılmamış "Sayfa n" adı. */
	public static String yeniAd() {
		RunSayfalari.Koleksiyon k = koleksiyon();
		List<String> adlar = new ArrayList<>();
		for (RunSayfalari.Kayit r : k.sayfalar()) adlar.add(ad(r).toLowerCase(Locale.ROOT));
		for (int n = k.sayfalar().size() + 1; ; n++) {
			String a = I18n.get("sampiyonlar.run_sayfa.varsayilan_ad", n);
			if (!adlar.contains(a.toLowerCase(Locale.ROOT))) return a;
		}
	}

	/** Kopyanın adı: "<ad> (kopya)", ad sınırına sığacak kadar kısaltılır. */
	public static String kopyaAdi(String ad) {
		String ek = I18n.get("sampiyonlar.run_sayfa.kopya_eki");
		int sinir = RunSayfalari.adSiniri();
		int kalan = Math.max(1, sinir - ek.codePointCount(0, ek.length()));
		String kok = ad.strip();
		if (kok.codePointCount(0, kok.length()) > kalan) kok = kok.substring(0, kok.offsetByCodePoints(0, kalan)).strip();
		return kok + ek;
	}

	/** Sayfa ana ve ikincil ağacı ("" = çözülemedi). */
	public static String[] agaclar(String dize) {
		if (dize == null) return new String[] {"", ""};
		String[] a = dize.split(",");
		return new String[] {a.length > 0 ? Runler.agac(a[0]) : "", a.length > 4 ? Runler.agac(a[4]) : ""};
	}

	/** Kart ipucu: ağaç adları ve seçili rünlerin adları. */
	public static List<net.minecraft.network.chat.Component> runListesi(String dize) {
		List<net.minecraft.network.chat.Component> l = new ArrayList<>();
		if (dize == null) return l;
		String[] a = dize.split(",");
		String[] ag = agaclar(dize);
		for (int i = 0; i < a.length; i++) {
			if (i == 0 && !ag[0].isEmpty()) l.add(Ceviri.runAgaciAdi(ag[0]).withColor(Runler.agacRengi(ag[0])));
			if (i == 4 && !ag[1].isEmpty()) l.add(Ceviri.runAgaciAdi(ag[1]).withColor(Runler.agacRengi(ag[1])));
			if (i == 6) l.add(net.minecraft.network.chat.Component.translatable("sampiyonlar.run_secim.parcalar").withColor(0xB8C0D0));
			boolean parca = i >= 6;
			if (parca ? Runler.parca(a[i]) == null : Runler.run(a[i]) == null) continue;
			net.minecraft.network.chat.MutableComponent ad = parca ? Ceviri.parcaAdi(a[i]) : Ceviri.runAdi(a[i]);
			l.add(net.minecraft.network.chat.Component.literal(i == 0 ? " ◆ " : "  · ").append(ad)
					.withColor(i == 0 ? 0xFFD86A : parca ? 0xA8B0C0 : 0xE0E0E0));
		}
		return l;
	}

	// --- Gönderme ----------------------------------------------------------------------------------------------

	public static boolean gonder(String islem, String hedef, String ad, String dize) {
		if (!ClientPlayNetworking.canSend(RunSayfaIslemPayload.TYPE)) return false;
		ClientPlayNetworking.send(new RunSayfaIslemPayload(islem, hedef, ad == null ? "" : ad, dize == null ? "" : dize));
		return true;
	}

	/** Etkin hedef (sunucunun bildirdiği). */
	public static String etkin() {
		return koleksiyon().etkinHedef();
	}

	/** Maç oyun aşamasında etkin sayfa değişmez (sunucu da reddeder; düğmeler soluk). */
	public static boolean etkinKilitli() {
		return Gorus.macta();
	}
}
