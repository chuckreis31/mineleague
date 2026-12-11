package com.kuzencraft.sampiyonlar.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.DukkanKurali;
import com.kuzencraft.sampiyonlar.mac.Oneriler;
import com.kuzencraft.sampiyonlar.mac.Totemler;
import com.kuzencraft.sampiyonlar.network.DukkanPayload;
import com.kuzencraft.sampiyonlar.network.DurumPingPayload;
import com.kuzencraft.sampiyonlar.network.EnvanterPayload;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Dükkân (P), LoL dükkânının düzeninde (özgün çizim): üstte "Önerilen" / "Tüm Eşyalar" sekmeleri, arama kutusu (Ctrl+L ya da
 * Ctrl+Enter), ızgara / liste düğmesi; Tüm Eşyalar'da solda stat ve tür süzgeçleri, ortada kademe bölümleri (Başlangıç →
 * Temel → Destansı → Efsanevi, bölüm içinde fiyata göre); Önerilen'de oynanan rolün blokları (mac/Oneriler, botlarla aynı veri).
 * Sağ panel: seçili eşyanın "Şuna dönüşür" satırı, "Gerekenler" tarif ağacı (sahip olunan parça yeşil) ve ayrıntısı +
 * Satın al. Altta kendi yuvaların (sağ tık satar), totem, altın, Geri al ve tek satırlık ipucu.
 * Sol tık seçer; çift tık ya da sağ tık satın alır (çift tık = aynı eşyaya {@link #CIFT_TIK_MS} içinde iki sol tık).
 * Sağ çift tık (aynı eşyaya {@link #SAG_CIFT_TIK_MS} içinde iki sağ tık) hedef eşya seçer/kaldırır: sağ tıkla satın alma o
 * kadar bekler, ikinci sağ tık gelirse satın alınmaz. Hedef seçiliyken panelde öne çıkan düğme (ya da {@code H}) parası yeten
 * sıradaki parçayı alır ({@link DukkanKurali#siradakiParca}). Tarif ağacındaki parçaya sağ tık seçimi değiştirmez (üst eşya
 * görünümde kalır); ağaçtaki tik eldeki parça sayısı kadar ({@link DukkanKurali#sahipDugumler}).
 * Fiyat sahip olunan parçalar düşülmüş gösterilir (LoL tarifi). Alışveriş yalnızca fıskiyede ya da ölüyken (sunucu denetler);
 * alınamama nedeni {@link DukkanKurali} ile önceden gösterilir.
 */
public class DukkanEkrani extends Screen {
	public static final int ONERILEN = 0, TUM = 1, SETLER = 2;
	private static final String[] SEKME_ADLARI = {"sampiyonlar.dukkan.sekme.onerilen", "sampiyonlar.dukkan.sekme.tum", "sampiyonlar.ayar.set.sekme"};
	/** Son açık sekme ve görünüm (ekran yeniden açılınca hatırlanır). */
	static int sekme = ONERILEN;
	static boolean listeGorunumu;
	/** Seçili süzgeçler (Tüm Eşyalar): statlar birlikte (hepsi olmalı), türler biri. */
	private static final Set<String> STAT_SECIM = new LinkedHashSet<>(), TUR_SECIM = new LinkedHashSet<>();
	/** Aynı eşyaya bu kadar ms içinde ikinci sol tık = çift tık (satın alır). */
	static final long CIFT_TIK_MS = 400;
	/** Aynı eşyaya bu kadar ms içinde ikinci sağ tık = hedef eşya (satın alma bu kadar bekler). */
	static final long SAG_CIFT_TIK_MS = 300;

	/** Süzgeç: ad = çeviri anahtarının sonu (sampiyonlar.dukkan.suzgec.&lt;ad&gt;), değerler = stat anahtarları ya da eşya türleri. */
	private record Suzgec(String ad, Set<String> degerler) {}

	private static final List<Suzgec> STAT_TANIMLARI = List.of(
			new Suzgec("ad", Set.of("ad")), new Suzgec("ap", Set.of("ap", "apCarpan")), new Suzgec("saldiriHizi", Set.of("saldiriHizi")),
			new Suzgec("kritik", Set.of("kritik", "kritikHasari")), new Suzgec("isabet", Set.of("isabet")),
			new Suzgec("can", Set.of("can", "canYenilemeDuz", "canYenilemeYuzde")), new Suzgec("zirh", Set.of("zirh")),
			new Suzgec("buyuDirenci", Set.of("buyuDirenci")), new Suzgec("mana", Set.of("mana", "manaYenilemeYuzde")),
			new Suzgec("yetenekHizi", Set.of("yetenekHizi", "ultiYetenekHizi")), new Suzgec("hareket", Set.of("hareket", "hareketDuz")),
			new Suzgec("canCalma", Set.of("canCalma", "tumCanCalma")), new Suzgec("delme", Set.of("buyuDelme", "yuzdeBuyuDelme", "yuzdeZirhDelme", "olumculluk")));
	private static final List<Suzgec> TUR_TANIMLARI = List.of(
			new Suzgec("tur.baslangic", Set.of("baslangic", "orman")), new Suzgec("tur.tuketim", Set.of("tuketim", "totem")),
			new Suzgec("tur.cizme", Set.of("cizme")), new Suzgec("tur.temel", Set.of("temel")), new Suzgec("tur.destansi", Set.of("destansi")),
			new Suzgec("tur.efsanevi", Set.of("efsanevi", "donusum")));
	/** Kademe bölümleri (Tüm Eşyalar); adı sampiyonlar.dukkan.bolum.&lt;ad&gt;. */
	private static final String[] KADEMELER = {"baslangic", "temel", "destansi", "efsanevi"};

	/** Gösterilen statlar (sıralı) → yüzde mi; adları sampiyonlar.stat.&lt;anahtar&gt; çevirisinde. */
	private static final Map<String, Boolean> STAT_ADLARI = new LinkedHashMap<>();

	static {
		for (String s : new String[] {"ad", "ap", "can", "mana", "zirh", "buyuDirenci", "hareketDuz", "yetenekHizi", "ultiYetenekHizi",
				"canYenilemeDuz", "isabet", "buyuDelme", "olumculluk", "sihirdarBuyuHizi"}) STAT_ADLARI.put(s, false);
		for (String s : new String[] {"apCarpan", "saldiriHizi", "kritik", "kritikHasari", "hareket", "canYenilemeYuzde", "manaYenilemeYuzde",
				"canCalma", "tumCanCalma", "yuzdeBuyuDelme", "yuzdeZirhDelme", "sebat", "yavaslamaDirenci", "iyilesmeGucu", "iyilestirmeGucu", "otomatikAzaltma"}) {
			STAT_ADLARI.put(s, true);
		}
	}

	// --- Yerleşim (GUI pikseli) ---
	private static final int Y = EsyaHud.YUVA, KENAR = 6, UST_Y = 5, SEKME_H = 14, ICERIK_Y = 24, ALT_H = 33;
	private static final int IZGARA_G = 28, IZGARA_Y = 29, KART_Y = 22, KART_EN_AZ = 136, BASLIK_Y = 12, SATIR = 9, BIRIM = Y + 1;
	private static final int ALTIN = AltPanel.ALTIN, YAZI = AltPanel.YAZI, SOLUK = 0xFF8C93A0, BASLIK = 0xFFB8C0D0, KIRMIZI = 0xFFFF6A6A,
			YESIL = 0xFF60E070, EFSANEVI = 0xFFFFA040;

	/** Liste içi kutu (içerik koordinatı: kaydırmasız, listenin sol üstüne göre) ya da panel/yuva kutusu (ekran koordinatı). */
	private record Kutu(String id, int x, int y, int w, int h) {
		boolean icinde(double mx, double my, int ox, int oy) {
			return mx >= ox + x && mx < ox + x + w && my >= oy + y && my < oy + y + h;
		}
	}

	private record Baslik(String metin, int y) {}

	/** Süzgeç satırı (ekran koordinatı, kaydırma dahil değil: içerik y'si). */
	private record Satir(String grup, String ad, int y) {}

	private final List<Kutu> kutular = new ArrayList<>();
	private final List<Baslik> basliklar = new ArrayList<>();
	private final Map<String, List<String>> bolumIcerik = new LinkedHashMap<>();
	private final List<Kutu> panelKutulari = new ArrayList<>();
	/** Tik çizilen panel kutularının sırası (testler için). */
	private final List<Integer> panelTikleri = new ArrayList<>();
	private final List<Satir> filtreSatirlari = new ArrayList<>();
	private int altY, panelX, panelG, filtreG, listeX, listeY, listeG, listeH, icerikH, filtreH, gorunumX, aramaSag;
	private final int[] sekmeX = new int[4];
	private String seciliSetId = "";
	private int setOncekiX, setSonrakiX, setYeniX, setYeniG, setDuzenleX, setDuzenleG;
	private double kaydirma, filtreKaydirma;
	private int ustKaydirma, detayKaydirma;
	/** Panel bölgeleri (her karede hesaplanır): dönüşür satırı ve ayrıntı metni (kaydırma için). */
	private int ustSatirY, detayUst, detayAlt;
	private String secili = "";
	private EditBox arama;
	private String aramaMetni = "";
	private Button geriAlDugmesi, kapatDugmesi;
	/** "Satın al" düğmesi (her karede hesaplanır; genişlik 0 = yok). */
	private int alX, alY, alG;
	private String sonTikId = "";
	private long sonTikZaman;
	/** Sağ tıkla bekleyen satın alma (ikinci sağ tık gelirse hedef olur). */
	private String bekleyenAl = "";
	private long bekleyenZaman;
	/** Hedef düğmesi (her karede hesaplanır; genişlik 0 = yok). */
	private int hedefX, hedefY, hedefG;
	private static String mesaj = "";
	private static boolean mesajBasarili;
	private static long mesajZamani;

	public DukkanEkrani() {
		super(Component.translatable("sampiyonlar.dukkan.baslik"));
	}

	/** Sunucudan dükkan sonucu (hata ya da başarı); ekranın altında 4 sn gösterilir. */
	public static void mesajGeldi(boolean basarili, String metin) {
		mesaj = metin;
		mesajBasarili = basarili;
		mesajZamani = System.currentTimeMillis();
	}

	/** Bağlantı değişince (IstemciDurumu): sunucudan gelen son mesaj silinir. */
	static void sifirla() {
		mesaj = "";
	}

	// --- Veri ----------------------------------------------------------------------------------------------

	private static JsonObject esya(String id) {
		return LolVeri.esya(id);
	}

	private static String tur(JsonObject e) {
		return e.has("tur") ? e.get("tur").getAsString() : "";
	}

	private Champion oynanan() {
		String id = minecraft == null || minecraft.player == null ? null : minecraft.player.getAttached(Sampiyonlar.SECILI_SAMPIYON);
		return id == null || id.isEmpty() ? null : ChampionRegistry.get(id);
	}

	private String rol() {
		String r = minecraft == null || minecraft.player == null ? null : minecraft.player.getAttached(Sampiyonlar.ROL);
		return r == null ? "" : r;
	}

	private boolean carpmali() {
		String b = minecraft == null || minecraft.player == null ? null : minecraft.player.getAttached(Sampiyonlar.SIHIRDAR_BUYULERI);
		return b != null && Arrays.asList(b.split(",")).contains("carpma");
	}

	private static List<String> sahip() {
		List<String> l = new ArrayList<>(EsyaHud.durum.esyalar());
		while (l.size() < Dukkan.yuvaSayisi()) l.add("");
		// Görev yuvası açıksa (Alt rol görevi) liste bir uzundur: son eleman o yuva (yalnız çizme; DukkanKurali böyle okur)
		return l.subList(0, Math.min(l.size(), Dukkan.yuvaSayisi() + 1));
	}

	/** Satın alınamama nedeni (çözülmüş metin) ya da null; altın ve fıskiye ayrı. */
	private String engel(String id, List<String> sahip) {
		String k = DukkanKurali.engel(id, sahip, EsyaHud.durum.adetler(), EsyaHud.durum.totem(), carpmali(),
				EsyaHud.durum.yavru().tuketildi(), SampiyonlarClient.stat.aktif() ? SampiyonlarClient.stat.seviye() : DukkanKurali.SEVIYE_YOK,
				EsyaHud.durum.rolTamam());
		return k == null ? null : Ceviri.coz(k).getString();
	}

	/** B1 (Dünyaların Ödülü -> 5 son yükseltme) ve B2 (Orta rol görevi -> 3. kademe çizmeler) dükkânda görünür mü? */
	private static boolean dukkanAcik(JsonObject e) {
		if (!Dukkan.dukkandaYok(e)) return true;
		if (e.has("destekSon") && e.get("destekSon").getAsBoolean() && sahip().contains("dunyanin_odulu")) return true;
		return e.has("rolGorevi") && e.get("rolGorevi").getAsString().equals(EsyaHud.durum.rolTamam());
	}

	private static int fiyat(String id, List<String> sahip) {
		int f = Dukkan.fiyat(id, sahip);
		return Totemler.KONTROL.equals(id)
				? com.kuzencraft.sampiyonlar.mac.RolGorevi.kontrolTotemiFiyati(EsyaHud.durum.rolTamam(), f) : f;
	}

	/** Eşyanın kademesi: 0 başlangıç/tüketim, 1 temel (parçasız çizme dahil), 2 destansı (yükseltilmiş çizme), 3 efsanevi. */
	private static int kademe(JsonObject e) {
		return switch (tur(e)) {
			case "baslangic", "orman", "tuketim", "totem" -> 0;
			case "temel" -> 1;
			case "cizme" -> e.has("parcalar") ? 2 : 1;
			case "destansi" -> 2;
			default -> 3;
		};
	}

	/** Eşya adları (aramada; dil dosyalarından, istemcinin dilinden bağımsız iki dil). */
	private static Map<String, List<String>> adlar;

	private static List<String> aramaAdlari(String id) {
		if (adlar == null) {
			Map<String, List<String>> m = new HashMap<>();
			for (String dil : new String[] {"tr_tr", "en_us"}) {
				try (InputStream in = DukkanEkrani.class.getResourceAsStream("/assets/sampiyonlar/lang/" + dil + ".json")) {
					if (in == null) continue;
					JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
					for (Map.Entry<String, JsonElement> e : o.entrySet()) {
						String k = e.getKey();
						if (!k.startsWith("sampiyonlar.esya.") || k.indexOf('.', "sampiyonlar.esya.".length()) >= 0) continue;
						m.computeIfAbsent(k.substring("sampiyonlar.esya.".length()), x -> new ArrayList<>()).add(SecimEkrani.normal(e.getValue().getAsString()));
					}
				} catch (Exception ex) {
					Sampiyonlar.LOGGER.warn("dükkân araması: {} okunamadı: {}", dil, ex.toString());
				}
			}
			// LoL adları ve kısaltmalar (ekranda görünmez; dosya yoksa arama yalnız özgün adla): araclar/arama_takma_adlari.py
			try (InputStream in = DukkanEkrani.class.getResourceAsStream("/assets/sampiyonlar/arama_esya_takma_adlari.json")) {
				if (in != null) {
					JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
					for (Map.Entry<String, JsonElement> e : o.entrySet()) {
						if (e.getKey().startsWith("_") || !e.getValue().isJsonArray()) continue;
						List<String> l = m.computeIfAbsent(e.getKey(), x -> new ArrayList<>());
						for (JsonElement a : e.getValue().getAsJsonArray()) l.add(SecimEkrani.normal(a.getAsString()));
					}
				}
			} catch (Exception ex) {
				Sampiyonlar.LOGGER.warn("dükkân araması: arama_esya_takma_adlari.json okunamadı: {}", ex.toString());
			}
			adlar = m;
		}
		return adlar.getOrDefault(id, List.of());
	}

	/** Eşya aramaya uyuyor mu? (gösterilen ad, Türkçe ve İngilizce ad, kimlik; büyük/küçük harf ve aksan duyarsız) */
	public static boolean aramayaUyar(String id, String aramaNormal) {
		if (aramaNormal.isEmpty()) return true;
		JsonObject e = esya(id);
		if (e == null) return false;
		if (SecimEkrani.normal(Ceviri.esyaAdi(id).getString()).contains(aramaNormal) || SecimEkrani.normal(e.get("ad").getAsString()).contains(aramaNormal)) {
			return true;
		}
		for (String a : aramaAdlari(id)) if (a.contains(aramaNormal)) return true;
		return false;
	}

	private static boolean suzgeceUyar(JsonObject e) {
		JsonObject st = e.getAsJsonObject("statlar");
		for (Suzgec s : STAT_TANIMLARI) {
			if (!STAT_SECIM.contains(s.ad())) continue;
			boolean var = false;
			for (String k : s.degerler()) if (st != null && st.has(k)) var = true;
			if (!var) return false;
		}
		if (TUR_SECIM.isEmpty()) return true;
		for (Suzgec s : TUR_TANIMLARI) if (TUR_SECIM.contains(s.ad()) && s.degerler().contains(tur(e))) return true;
		return false;
	}

	/** Yalnız verideki eşyalarda karşılığı olan süzgeçler (boş süzgeç gösterilmez). */
	private static List<Suzgec> doluSuzgecler(List<Suzgec> tanimlar, boolean stat) {
		List<Suzgec> l = new ArrayList<>();
		for (Suzgec s : tanimlar) {
			for (Map.Entry<String, JsonElement> en : LolVeri.ekonomi().getAsJsonObject("esyalar").entrySet()) {
				JsonObject e = en.getValue().getAsJsonObject();
				if (!dukkanAcik(e)) continue;
				boolean var = false;
				if (stat) {
					for (String k : s.degerler()) if (e.has("statlar") && e.getAsJsonObject("statlar").has(k)) var = true;
				} else {
					var = s.degerler().contains(tur(e));
				}
				if (var) {
					l.add(s);
					break;
				}
			}
		}
		return l;
	}

	/** {@code id}'yi tarifinde parça olarak kullanan eşyalar (LoL dükkânındaki "Şuna dönüşür" satırı). */
	static List<String> ustEsyalar(String id) {
		List<String> l = new ArrayList<>();
		if (id == null || id.isEmpty()) return l;
		for (Map.Entry<String, JsonElement> en : LolVeri.ekonomi().getAsJsonObject("esyalar").entrySet()) {
			// Dükkânda satılmayan (kilitli rol görevi çizmeleri, destek sonları, rün eşyaları) gösterilmez; dönüşüm eşyaları gösterilir
			if (!dukkanAcik(en.getValue().getAsJsonObject())) continue;
			if (DukkanKurali.parcalari(en.getKey()).contains(id)) l.add(en.getKey());
		}
		return l;
	}

	// --- Kurulum ve yerleşim ---------------------------------------------------------------------------------

	@Override
	protected void init() {
		alt = false;
		ctrl = false;
		if (oynanan() == null && sekme == ONERILEN) sekme = TUM;
		altY = this.height - ALT_H;
		panelG = Math.max(128, Math.min(210, (int) (this.width * 0.34)));
		panelX = this.width - KENAR - panelG;
		int solSag = panelX - 8;
		gorunumX = solSag - 30;
		int tabPad = solSag < 310 ? 6 : 12;
		int x = KENAR;
		for (int i = 0; i < 3; i++) {
			sekmeX[i] = x;
			x += this.font.width(I18n.get(SEKME_ADLARI[i])) + tabPad + 2;
		}
		sekmeX[3] = x;
		int aramaX = sekmeX[3] + 4;
		int aramaG = Math.max(24, Math.min(150, gorunumX - 4 - aramaX));
		aramaSag = aramaX + aramaG;
		arama = new EditBox(this.font, aramaX, UST_Y, aramaG, SEKME_H, Component.translatable("sampiyonlar.dukkan.ara"));
		arama.setMaxLength(32);
		arama.setHint(Component.translatable("sampiyonlar.dukkan.ara").withColor(0xFF707884));
		arama.setValue(aramaMetni);
		arama.setResponder(m -> {
			aramaMetni = m;
			if (!m.isEmpty() && sekme == ONERILEN) {
				sekme = TUM;
				yerlesim();
			} else {
				yenile();
			}
		});
		addRenderableWidget(arama);
		kapatDugmesi = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.ekran.kapat"), b -> onClose())
				.bounds(this.width - KENAR - 44, altY + 4, 44, 16).build());
		// Geri al (LoL "Undo"): son satın alma/satma; mantık sunucuda (Dukkan.geriAl), yığın boşsa pasif
		geriAlDugmesi = addRenderableWidget(Button.builder(Component.translatable("sampiyonlar.dukkan.geri_al"),
				b -> ClientPlayNetworking.send(new DukkanPayload(DukkanPayload.GERI_AL, "", 0)))
				.tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("sampiyonlar.dukkan.geri_al_ipucu")))
				.bounds(kapatDugmesi.getX() - 4 - 54, altY + 4, 54, 16).build());
		geriAlDugmesi.active = EsyaHud.durum.geriAlinabilir() && EsyaHud.durum.dukkanda();
		if (secili.isEmpty() && sekme == ONERILEN) {
			List<String> c = Oneriler.blok(oynanan(), rol(), "cekirdek");
			if (!c.isEmpty()) secili = c.get(0);
		}
		yerlesim();
	}

	/** Arama kutusu kendiliğinden odaklanmaz (P yeniden basılınca dükkân kapansın; Ctrl+L odaklar). */
	@Override
	protected void setInitialFocus() {}

	/** Sekmeye göre sütunlar: Tüm Eşyalar'da solda süzgeç sütunu. */
	private void yerlesim() {
		filtreG = 0;
		if (sekme == TUM) {
			int en = this.font.width(I18n.get("sampiyonlar.dukkan.suzgec.statlar")) + this.font.width(I18n.get("sampiyonlar.dukkan.suzgec.temizle")) + 6;
			for (Suzgec s : STAT_TANIMLARI) en = Math.max(en, this.font.width(I18n.get("sampiyonlar.dukkan.suzgec." + s.ad())) + 11);
			for (Suzgec s : TUR_TANIMLARI) en = Math.max(en, this.font.width(I18n.get("sampiyonlar.dukkan.suzgec." + s.ad())) + 11);
			filtreG = Math.max(54, Math.min(Math.min(92, en), (panelX - 8 - KENAR) / 3));
		}
		listeX = filtreG > 0 ? KENAR + filtreG + 6 : KENAR;
		listeY = ICERIK_Y;
		listeG = panelX - 8 - listeX;
		listeH = altY - 4 - listeY;
		filtreSatirlari.clear();
		if (filtreG > 0) {
			int y = 0;
			filtreSatirlari.add(new Satir("baslik", "statlar", y));
			y += SATIR + 1;
			for (Suzgec s : doluSuzgecler(STAT_TANIMLARI, true)) {
				filtreSatirlari.add(new Satir("stat", s.ad(), y));
				y += SATIR;
			}
			y += 3;
			filtreSatirlari.add(new Satir("baslik", "tur", y));
			y += SATIR + 1;
			for (Suzgec s : doluSuzgecler(TUR_TANIMLARI, false)) {
				filtreSatirlari.add(new Satir("tur", s.ad(), y));
				y += SATIR;
			}
			filtreH = y;
		}
		yenile();
	}

	/** Gösterilecek bölümleri ve kutuları yeniden kur (sekme, süzgeç, arama ya da görünüm değişince). */
	private void yenile() {
		bolumIcerik.clear();
		if (sekme == ONERILEN) {
			Champion c = oynanan();
			for (String b : Oneriler.BLOKLAR) bolumIcerik.put("sampiyonlar.dukkan.oneri." + b, Oneriler.blok(c, rol(), b));
		} else if (sekme == SETLER) {
			EsyaSetleri.SetKaydi sec = aktifSet();
			if (sec != null) {
				for (EsyaSetleri.Blok b : sec.bloklar()) {
					if (!b.esyalar().isEmpty()) bolumIcerik.put(b.ad(), b.esyalar());
				}
			}
		} else {
			String q = SecimEkrani.normal(aramaMetni);
			List<List<String>> kademe = new ArrayList<>();
			for (int i = 0; i < KADEMELER.length; i++) kademe.add(new ArrayList<>());
			for (Map.Entry<String, JsonElement> en : LolVeri.ekonomi().getAsJsonObject("esyalar").entrySet()) {
				JsonObject e = en.getValue().getAsJsonObject();
				if (!dukkanAcik(e)) continue; // rünlerin verdiği eşyalar (bisküvi, iksir, bedava çizme) dükkânda yok
				if (suzgeceUyar(e) && aramayaUyar(en.getKey(), q)) kademe.get(kademe(e)).add(en.getKey());
			}
			Comparator<String> sira = Comparator.comparingInt((String id) -> esya(id).get("altin").getAsInt())
					.thenComparing(id -> Ceviri.esyaAdi(id).getString());
			for (int i = 0; i < KADEMELER.length; i++) {
				kademe.get(i).sort(sira);
				if (!kademe.get(i).isEmpty()) bolumIcerik.put("sampiyonlar.dukkan.bolum." + KADEMELER[i], kademe.get(i));
			}
		}
		kutular.clear();
		basliklar.clear();
		int y = sekme == ONERILEN ? BASLIK_Y + 2 : 0;
		int ic = listeG - 6; // kaydırma çubuğuna yer
		int sutun, w, h, ara;
		if (listeGorunumu) {
			sutun = Math.max(1, (ic + 3) / (KART_EN_AZ + 3));
			ara = 3;
			w = (ic - (sutun - 1) * ara) / sutun;
			h = KART_Y;
		} else {
			sutun = Math.max(1, ic / IZGARA_G);
			ara = 0;
			w = IZGARA_G;
			h = IZGARA_Y;
		}
		for (Map.Entry<String, List<String>> b : bolumIcerik.entrySet()) {
			if (b.getValue().isEmpty()) continue;
			basliklar.add(new Baslik(b.getKey(), y));
			y += BASLIK_Y;
			List<String> l = b.getValue();
			for (int i = 0; i < l.size(); i++) kutular.add(new Kutu(l.get(i), (i % sutun) * (w + ara), y + (i / sutun) * (h + 2), w, h));
			y += ((l.size() + sutun - 1) / sutun) * (h + 2) + 4;
		}
		icerikH = y;
		kaydirma = Math.max(0, Math.min(kaydirma, maksKaydirma()));
	}

	private void sekmeSec(int s) {
		if (sekme == s) return;
		sekme = s;
		kaydirma = 0;
		if (s == ONERILEN && arama != null && !aramaMetni.isEmpty()) {
			aramaMetni = "";
			arama.setValue(""); // yanıtlayıcı yenile() çağırır
		}
		yerlesim();
	}

	private void sec(String id) {
		if (!id.equals(secili)) {
			detayKaydirma = 0;
			ustKaydirma = 0;
		}
		secili = id;
	}

	// --- Çizim ------------------------------------------------------------------------------------------------

	/** Arka plan: bulanıklığın üstüne üç özgün plaka (sol: sekmeler + liste, sağ: panel, alt: envanter şeridi). */
	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float a) {
		super.extractBackground(g, mx, my, a);
		AltPanel.plaka(g, KENAR - 4, 2, panelX - 4, altY - 1);
		g.fill(KENAR - 3, ICERIK_Y - 3, panelX - 5, ICERIK_Y - 2, AltPanel.KENAR);
		AltPanel.plaka(g, panelX - 3, 2, this.width - KENAR + 4, altY - 1);
		AltPanel.plaka(g, KENAR - 4, altY + 1, this.width - KENAR + 4, this.height - 1);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
		if (geriAlDugmesi != null) geriAlDugmesi.active = EsyaHud.durum.geriAlinabilir() && EsyaHud.durum.dukkanda();
		super.extractRenderState(g, mx, my, a);
		EnvanterPayload d = EsyaHud.durum;
		List<String> sahip = sahip();
		List<FormattedCharSequence> ipucu = null;

		// Sekmeler ve görünüm düğmeleri
		for (int i = 0; i < 3; i++) {
			boolean acik = sekme == i, ust = icinde(mx, my, sekmeX[i], UST_Y, sekmeX[i + 1] - 2 - sekmeX[i], SEKME_H);
			g.fill(sekmeX[i], UST_Y, sekmeX[i + 1] - 2, UST_Y + SEKME_H, acik ? 0xFF2C3846 : ust ? 0xFF1E2833 : 0xFF141C24);
			g.outline(sekmeX[i], UST_Y, sekmeX[i + 1] - 2 - sekmeX[i], SEKME_H, acik ? AltPanel.KENAR_ACIK : AltPanel.KENAR);
			g.centeredText(this.font, I18n.get(SEKME_ADLARI[i]), (sekmeX[i] + sekmeX[i + 1] - 2) / 2, UST_Y + 3, acik ? ALTIN : YAZI);
		}
		for (int i = 0; i < 2; i++) {
			int x = gorunumX + i * 15;
			boolean acik = listeGorunumu == (i == 1), ust = icinde(mx, my, x, UST_Y, 14, SEKME_H);
			g.fill(x, UST_Y, x + 14, UST_Y + SEKME_H, acik ? 0xFF2C3846 : ust ? 0xFF1E2833 : 0xFF141C24);
			g.outline(x, UST_Y, 14, SEKME_H, acik ? AltPanel.KENAR_ACIK : AltPanel.KENAR);
			int r = acik ? ALTIN : SOLUK;
			if (i == 0) {
				for (int k = 0; k < 4; k++) g.fill(x + 3 + (k % 2) * 5, UST_Y + 3 + (k / 2) * 5, x + 7 + (k % 2) * 5, UST_Y + 7 + (k / 2) * 5, r);
			} else {
				for (int k = 0; k < 3; k++) g.fill(x + 3, UST_Y + 3 + k * 3, x + 11, UST_Y + 5 + k * 3, r);
			}
			if (ust) ipucu = List.of(Component.translatable(i == 0 ? "sampiyonlar.dukkan.gorunum.izgara" : "sampiyonlar.dukkan.gorunum.liste").getVisualOrderText());
		}

		if (filtreG > 0) filtreCiz(g, mx, my);
		List<FormattedCharSequence> l = listeCiz(g, mx, my, sahip, d.altin());
		if (l != null) ipucu = l;
		l = panelCiz(g, mx, my, sahip, d.altin());
		if (l != null) ipucu = l;
		l = altCiz(g, mx, my, sahip, d);
		if (l != null) ipucu = l;
		if (ipucu != null) g.setTooltipForNextFrame(this.font, ipucu, mx, my);
	}

	/** Kırpılmış tek satır yazı (genişliği aşan sona "…" alır). */
	private void yaz(GuiGraphicsExtractor g, String s, int x, int y, int en, int renk) {
		g.text(this.font, kirp(s, en), x, y, renk, true);
	}

	private String kirp(String s, int en) {
		if (en <= 0) return "";
		if (this.font.width(s) <= en) return s;
		return this.font.plainSubstrByWidth(s, Math.max(0, en - this.font.width("…"))) + "…";
	}

	private static boolean icinde(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	private void filtreCiz(GuiGraphicsExtractor g, int mx, int my) {
		int ust = listeY, alt = altY - 4;
		g.enableScissor(KENAR, ust, KENAR + filtreG, alt);
		int oy = ust - (int) filtreKaydirma;
		for (Satir s : filtreSatirlari) {
			int y = oy + s.y();
			if (y + SATIR < ust || y > alt) continue;
			if (s.grup().equals("baslik")) {
				String t = I18n.get("sampiyonlar.dukkan.suzgec." + s.ad());
				if (s.ad().equals("statlar")) {
					String tm = I18n.get("sampiyonlar.dukkan.suzgec.temizle");
					int tx = KENAR + filtreG - 3 - this.font.width(tm);
					boolean bos = STAT_SECIM.isEmpty() && TUR_SECIM.isEmpty();
					boolean tUst = icinde(mx, my, tx, y, this.font.width(tm), SATIR);
					g.text(this.font, tm, tx, y, bos ? 0xFF505862 : tUst ? ALTIN : 0xFF9AB8E0, true);
					yaz(g, t, KENAR, y, tx - KENAR - 3, ALTIN);
				} else {
					yaz(g, t, KENAR, y, filtreG, ALTIN);
				}
				continue;
			}
			boolean secik = (s.grup().equals("stat") ? STAT_SECIM : TUR_SECIM).contains(s.ad());
			boolean ustunde = icinde(mx, my, KENAR, y, filtreG, SATIR) && my >= ust && my < alt;
			g.fill(KENAR, y + 1, KENAR + 7, y + 8, 0xFF0C1218);
			g.outline(KENAR, y + 1, 7, 7, secik ? ALTIN : ustunde ? 0xFFB0B8C4 : 0xFF4A5560);
			if (secik) g.fill(KENAR + 2, y + 3, KENAR + 5, y + 6, ALTIN);
			yaz(g, I18n.get("sampiyonlar.dukkan.suzgec." + s.ad()), KENAR + 10, y, filtreG - 10, secik ? ALTIN : ustunde ? 0xFFFFFFFF : YAZI);
		}
		g.disableScissor();
		if (filtreH > alt - ust) kaydirmaCubugu(g, KENAR + filtreG + 1, ust, alt - ust, filtreKaydirma, filtreH);
	}

	private void kaydirmaCubugu(GuiGraphicsExtractor g, int x, int y, int h, double kay, int toplam) {
		if (toplam <= h) return;
		int boy = Math.max(10, h * h / toplam);
		int bas = y + (int) ((h - boy) * (kay / (toplam - h)));
		g.fill(x, y, x + 2, y + h, 0x40FFFFFF);
		g.fill(x, bas, x + 2, bas + boy, 0xC0D8C080);
	}

	private List<EsyaSetleri.SetKaydi> uygunSetler() {
		Champion c = oynanan();
		return EsyaSetleri.sampiyonIcin(c != null ? c.id() : "");
	}

	private EsyaSetleri.SetKaydi aktifSet() {
		List<EsyaSetleri.SetKaydi> l = uygunSetler();
		if (l.isEmpty()) return null;
		for (EsyaSetleri.SetKaydi s : l) if (s.id().equals(seciliSetId)) return s;
		seciliSetId = l.get(0).id();
		return l.get(0);
	}

	private int icerikListeY() {
		return sekme == SETLER ? listeY + 20 : listeY;
	}

	private int icerikListeH() {
		return Math.max(20, listeH - (sekme == SETLER ? 20 : 0));
	}

	private int maksKaydirma() {
		return Math.max(0, icerikH - icerikListeH());
	}

	private void setCubuguCiz(GuiGraphicsExtractor g, int mx, int my) {
		setOncekiX = setSonrakiX = setYeniX = setYeniG = setDuzenleX = setDuzenleG = 0;
		List<EsyaSetleri.SetKaydi> setler = uygunSetler();
		EsyaSetleri.SetKaydi sec = aktifSet();
		int y = listeY + 1;
		int sag = listeX + listeG - 4;
		String yeniAd = I18n.get("sampiyonlar.ayar.set.yeni");
		setYeniG = Math.min(72, this.font.width(yeniAd) + 8);
		setYeniX = sag - setYeniG;
		boolean yeniUst = icinde(mx, my, setYeniX, y, setYeniG, 15);
		g.fill(setYeniX, y, setYeniX + setYeniG, y + 15, yeniUst ? 0xFF284638 : 0xFF1A3024);
		g.outline(setYeniX, y, setYeniG, 15, yeniUst ? ALTIN : 0xFF4A7A5A);
		g.centeredText(this.font, kirp(yeniAd, setYeniG - 4), setYeniX + setYeniG / 2, y + 4, 0xFF9AE0A0);

		int solSon = setYeniX - 3;
		if (sec != null) {
			String duzAd = I18n.get("sampiyonlar.ayar.set.duzenle");
			setDuzenleG = Math.min(54, this.font.width(duzAd) + 8);
			setDuzenleX = solSon - setDuzenleG;
			boolean duzUst = icinde(mx, my, setDuzenleX, y, setDuzenleG, 15);
			g.fill(setDuzenleX, y, setDuzenleX + setDuzenleG, y + 15, duzUst ? 0xFF2C3846 : 0xFF18222C);
			g.outline(setDuzenleX, y, setDuzenleG, 15, duzUst ? ALTIN : AltPanel.KENAR);
			g.centeredText(this.font, kirp(duzAd, setDuzenleG - 4), setDuzenleX + setDuzenleG / 2, y + 4, YAZI);
			solSon = setDuzenleX - 4;
		}

		setOncekiX = listeX;
		setSonrakiX = Math.max(listeX + 14, solSon - 12);
		boolean cok = setler.size() > 1;
		g.fill(setOncekiX, y, setOncekiX + 12, y + 15, cok && icinde(mx, my, setOncekiX, y, 12, 15) ? 0xFF2C3846 : 0xFF141C24);
		g.outline(setOncekiX, y, 12, 15, AltPanel.KENAR);
		g.centeredText(this.font, "<", setOncekiX + 6, y + 4, cok ? YAZI : SOLUK);

		g.fill(setSonrakiX, y, setSonrakiX + 12, y + 15, cok && icinde(mx, my, setSonrakiX, y, 12, 15) ? 0xFF2C3846 : 0xFF141C24);
		g.outline(setSonrakiX, y, 12, 15, AltPanel.KENAR);
		g.centeredText(this.font, ">", setSonrakiX + 6, y + 4, cok ? YAZI : SOLUK);

		int adX = setOncekiX + 14, adW = Math.max(10, setSonrakiX - 2 - adX);
		g.fill(adX, y, adX + adW, y + 15, 0xFF101820);
		g.outline(adX, y, adW, 15, AltPanel.KENAR);
		String ad = sec != null ? sec.ad() : I18n.get("sampiyonlar.ayar.set.yok");
		g.centeredText(this.font, kirp(ad, adW - 6), adX + adW / 2, y + 4, sec != null ? ALTIN : SOLUK);
	}

	private List<FormattedCharSequence> listeCiz(GuiGraphicsExtractor g, int mx, int my, List<String> sahip, int altin) {
		List<FormattedCharSequence> ipucu = null;
		if (sekme == SETLER) setCubuguCiz(g, mx, my);
		int ly = icerikListeY(), lh = icerikListeH();
		boolean fareIcinde = icinde(mx, my, listeX, ly, listeG, lh);
		g.enableScissor(listeX, ly, listeX + listeG, ly + lh);
		int oy = ly - (int) kaydirma;
		if (sekme == ONERILEN) {
			Champion c = oynanan();
			String tur = Oneriler.tur(c, rol());
			String ad = I18n.get("sampiyonlar.dukkan.tur." + tur) + (c == null ? "" : " · " + Ceviri.sampiyonAdi(c).getString());
			yaz(g, I18n.get("sampiyonlar.dukkan.oneri.baslik", ad), listeX, oy + 1, listeG - 8, YAZI);
		}
		for (Baslik b : basliklar) {
			int y = oy + b.y();
			String baslikMetin = sekme == SETLER ? b.metin() : I18n.get(b.metin());
			yaz(g, baslikMetin, listeX, y + 1, listeG - 8, BASLIK);
			g.fill(listeX, y + 10, listeX + listeG - 8, y + 11, 0x406E5E36);
		}
		if (kutular.isEmpty()) {
			String bosMetin = sekme == SETLER ? I18n.get("sampiyonlar.ayar.set.bos") : I18n.get("sampiyonlar.dukkan.sonuc_yok");
			g.centeredText(this.font, kirp(bosMetin, listeG - 10), listeX + listeG / 2, ly + 20, SOLUK);
		}
		for (Kutu k : kutular) {
			int x = listeX + k.x(), y = oy + k.y();
			if (y + k.h() < ly || y > ly + lh) continue;
			boolean ust = fareIcinde && k.icinde(mx, my, listeX, oy);
			esyaCiz(g, k, x, y, ust, sahip, altin);
			if (ust) ipucu = esyaIpucu(k.id(), sahip, altin, true);
		}
		g.disableScissor();
		kaydirmaCubugu(g, listeX + listeG - 3, ly, lh, kaydirma, icerikH);
		return ipucu;
	}

	/** Eşya kutusu: ızgarada simge + fiyat, listede kart (simge, ad, fiyat, tek satır stat özeti). */
	private void esyaCiz(GuiGraphicsExtractor g, Kutu k, int x, int y, boolean ust, List<String> sahip, int altin) {
		String id = k.id();
		JsonObject e = esya(id);
		if (e == null) return;
		int fiyat = fiyat(id, sahip);
		String engel = engel(id, sahip);
		boolean yeter = altin >= fiyat, alinir = yeter && engel == null, var = sahip.contains(id) || id.equals(EsyaHud.durum.totem()), sec = id.equals(secili);
		int cerceve = sec ? ALTIN : ust ? 0xFFFFE8A0 : engel != null ? 0xFF7A3434 : yeter ? 0xFF4A5A4A : 0xFF3A3A44;
		String f = fiyatYazisi(id, fiyat);
		int fRenk = !alinir ? (engel != null ? 0xFFB05A50 : 0xFF8A7A6A) : ALTIN;
		if (!listeGorunumu) {
			int ix = x + (k.w() - Y) / 2;
			if (ust || sec) g.fill(x, y, x + k.w(), y + k.h(), sec ? 0x40FFD86A : 0x30FFFFFF);
			EsyaHud.yuvaCiz(g, this.font, ix, y + 1, id, 1, cerceve);
			if (!alinir) g.fill(ix + 1, y + 2, ix + Y - 1, y + Y, 0x90000000);
			if (engel != null) kilitCiz(g, ix + 1, y + Y - 6);
			if (var) g.text(this.font, "✔", ix + Y - 5, y - 1, YESIL, true);
				if (id.equals(EsyaHud.durum.hedef())) hedefIsareti(g, ix, y + 1);
			g.centeredText(this.font, kirp(f, k.w()), x + k.w() / 2, y + Y + 2, fRenk);
		} else {
			g.fill(x, y, x + k.w(), y + k.h(), ust ? 0xFF22303C : 0xFF121A22);
			g.outline(x, y, k.w(), k.h(), sec ? ALTIN : ust ? 0xFF8A8060 : 0xFF2A3640);
			EsyaHud.yuvaCiz(g, this.font, x + 2, y + 2, id, 1, cerceve);
			if (!alinir) g.fill(x + 3, y + 3, x + 1 + Y, y + 1 + Y, 0x90000000);
			if (engel != null) kilitCiz(g, x + 3, y + Y - 5);
			if (var) g.text(this.font, "✔", x + Y - 3, y, YESIL, true);
				if (id.equals(EsyaHud.durum.hedef())) hedefIsareti(g, x + 2, y + 2);
			int fG = this.font.width(f) + 9;
			int fx = x + k.w() - 3 - fG;
			AltPanel.sikke(g, fx, y + 4);
			g.text(this.font, f, fx + 9, y + 3, fRenk, true);
			boolean efs = "efsanevi".equals(tur(e)) || "donusum".equals(tur(e));
			yaz(g, Ceviri.esyaAdi(id).getString(), x + Y + 5, y + 3, fx - (x + Y + 5) - 3, !alinir ? 0xFFA0A0A0 : efs ? EFSANEVI : YAZI);
			yaz(g, kisaOzet(id), x + Y + 5, y + 12, k.w() - Y - 8, SOLUK);
		}
	}

	/** Alınamayan eşyanın köşesinde küçük kırmızı kilit. */
	private static void kilitCiz(GuiGraphicsExtractor g, int x, int y) {
		g.fill(x + 1, y, x + 4, y + 1, 0xFFE05050);
		g.fill(x + 1, y, x + 2, y + 2, 0xFFE05050);
		g.fill(x + 3, y, x + 4, y + 2, 0xFFE05050);
		g.fill(x, y + 2, x + 5, y + 5, 0xFFE05050);
	}

	private static String fiyatYazisi(String id, int fiyat) {
		JsonObject e = esya(id);
		return e != null && "donusum".equals(tur(e)) ? "—" : String.valueOf(fiyat);
	}

	/** Liste kartının tek satırı: statlar (yoksa açıklama). */
	private static String kisaOzet(String id) {
		List<String> l = statSatirlari(id);
		return l.isEmpty() ? Ceviri.esyaAciklamasi(id).getString() : String.join(" · ", l);
	}

	private static List<String> statSatirlari(String id) {
		List<String> l = new ArrayList<>();
		JsonObject e = esya(id);
		if (e == null || !e.has("statlar")) return l;
		JsonObject st = e.getAsJsonObject("statlar");
		for (Map.Entry<String, Boolean> s : STAT_ADLARI.entrySet()) {
			if (!st.has(s.getKey())) continue;
			double v = st.get(s.getKey()).getAsDouble();
			l.add("+" + (s.getValue() ? trim(v * 100) + "%" : trim(v)) + " " + I18n.get("sampiyonlar.stat." + s.getKey()));
		}
		return l;
	}

	private static String trim(double v) {
		return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(Math.round(v * 10) / 10.0);
	}

	/** Üzerine gelince ipucu: ad, fiyat, statlar, açıklama (pasif/aktif adlarıyla), alınamama nedeni, tıklama. */
	private List<FormattedCharSequence> esyaIpucu(String id, List<String> sahip, int altin, boolean dukkanEsyasi) {
		JsonObject e = esya(id);
		List<FormattedCharSequence> l = new ArrayList<>();
		if (e == null) return l;
		int sarma = Math.max(120, Math.min(220, this.width / 2 - 20));
		boolean efs = "efsanevi".equals(tur(e)) || "donusum".equals(tur(e));
		l.addAll(this.font.split(Ceviri.esyaAdi(id).withColor(efs ? EFSANEVI : 0xFFFFD86A), sarma));
		int fiyat = fiyat(id, sahip), tam = e.get("altin").getAsInt();
		if (!"donusum".equals(tur(e))) {
			String f = fiyat < tam ? I18n.get("sampiyonlar.dukkan.fiyat_indirimli", fiyat, tam) : I18n.get("sampiyonlar.dukkan.fiyat", fiyat);
			l.add(Component.literal(f).withColor(altin >= fiyat ? ALTIN : KIRMIZI).getVisualOrderText());
		}
		for (String s : statSatirlari(id)) l.add(Component.literal(s).withColor(0xFFC8E0C8).getVisualOrderText());
		if (e.has("aciklama")) l.addAll(this.font.split(Ceviri.esyaAciklamasi(id).withColor(0xFFC8C8C8), sarma));
		String engel = engel(id, sahip);
		if (engel != null) l.addAll(this.font.split(Component.literal(engel).withColor(KIRMIZI), sarma));
		if (dukkanEsyasi) l.addAll(this.font.split(Component.translatable("sampiyonlar.dukkan.ipucu.dukkan_esyasi").withColor(0xFF9AE0A0), sarma));
		return l;
	}

	// --- Sağ panel ---------------------------------------------------------------------------------------------

	private List<FormattedCharSequence> panelCiz(GuiGraphicsExtractor g, int mx, int my, List<String> sahip, int altin) {
		panelKutulari.clear();
		panelTikleri.clear();
		alG = 0;
		hedefG = 0;
		int px = panelX, pg = panelG, py = UST_Y, alt = altY - 4;
		JsonObject kok = esya(secili);
		if (kok == null) {
			for (FormattedCharSequence s : this.font.split(Component.translatable("sampiyonlar.dukkan.esya_sec"), pg - 4)) {
				g.centeredText(this.font, s, px + pg / 2, py + 40, SOLUK);
				py += 10;
			}
			ustSatirY = detayUst = detayAlt = -1;
			return null;
		}
		List<FormattedCharSequence> ipucu = null;
		// 1. Şuna dönüşür (çoksa tekerlekle kaydırılır)
		List<String> ust = ustEsyalar(secili);
		yaz(g, I18n.get("sampiyonlar.dukkan.donusur_baslik", ust.size()), px, py, pg, BASLIK);
		ustSatirY = py + 10;
		int sigan = Math.max(1, pg / BIRIM);
		if (ust.isEmpty()) {
			yaz(g, I18n.get("efsanevi".equals(tur(kok)) ? "sampiyonlar.dukkan.son_esya" : "sampiyonlar.dukkan.ust_esya_yok"), px, ustSatirY + 5, pg, SOLUK);
		} else {
			ustKaydirma = Math.max(0, Math.min(ustKaydirma, ust.size() - sigan));
			for (int i = 0; i < Math.min(sigan, ust.size() - ustKaydirma); i++) {
				ipucu = panelSimge(g, ust.get(ustKaydirma + i), px + i * BIRIM, ustSatirY, mx, my, sahip, altin, ipucu, sahip.contains(ust.get(ustKaydirma + i)));
			}
			if (ustKaydirma > 0) okCiz(g, px, ustSatirY, "<");
			if (ustKaydirma + sigan < ust.size()) okCiz(g, px + Math.min(sigan, ust.size()) * BIRIM - 7, ustSatirY, ">");
		}
		// 2. Gerekenler: tarif ağacı (3 kat)
		int ty = ustSatirY + Y + 4;
		g.fill(px, ty - 2, px + pg, ty - 1, 0x606E5E36);
		yaz(g, I18n.get("sampiyonlar.dukkan.gerekenler"), px, ty + 1, pg, BASLIK);
		int ky = ty + 11;
		int orta = px + pg / 2 - Y / 2;
		ipucu = panelSimge(g, secili, orta, ky, mx, my, sahip, altin, ipucu, sahip.contains(secili));
		List<String> parcalar = DukkanKurali.parcalari(secili);
		// Eldeki parçalar tarif sırasıyla eşleşir: aynı parçadan iki tane isteyen tarifte (Çelik Yürek) elde bir tane varsa tek tik
		Set<String> dugum = DukkanKurali.sahipDugumler(secili, sahip);
		List<List<String>> torunlar = new ArrayList<>();
		int toplamTorun = 0;
		boolean torunVar = false;
		for (String p : parcalar) {
			List<String> t = DukkanKurali.parcalari(p);
			torunlar.add(t);
			toplamTorun += Math.max(1, t.size());
			torunVar |= !t.isEmpty();
		}
		int birim = Math.max(Y, Math.min(Y + 2, pg / Math.max(1, Math.max(parcalar.size(), toplamTorun))));
		int genis = Math.max(parcalar.size(), toplamTorun) * birim;
		int x = px + Math.max(0, (pg - genis) / 2);
		int y2 = ky + Y + 6, y3 = y2 + Y + 6;
		int cizgi = 0xFF606878;
		if (!parcalar.isEmpty()) g.fill(orta + Y / 2, ky + Y, orta + Y / 2 + 1, y2 - 3, cizgi);
		for (int i = 0; i < parcalar.size(); i++) {
			List<String> t = torunlar.get(i);
			int alan = Math.max(1, t.size()) * birim;
			int cx = x + alan / 2 - Y / 2;
			g.fill(Math.min(cx, orta) + Y / 2, y2 - 4, Math.max(cx, orta) + Y / 2 + 1, y2 - 3, cizgi);
			g.fill(cx + Y / 2, y2 - 4, cx + Y / 2 + 1, y2, cizgi);
			ipucu = panelSimge(g, parcalar.get(i), cx, y2, mx, my, sahip, altin, ipucu, dugum.contains(String.valueOf(i)));
			for (int j = 0; j < t.size(); j++) {
				int tx = x + j * birim;
				g.fill(cx + Y / 2, y2 + Y, cx + Y / 2 + 1, y3 - 3, cizgi);
				g.fill(Math.min(tx, cx) + Y / 2, y3 - 4, Math.max(tx, cx) + Y / 2 + 1, y3 - 3, cizgi);
				g.fill(tx + Y / 2, y3 - 4, tx + Y / 2 + 1, y3, cizgi);
				ipucu = panelSimge(g, t.get(j), tx, y3, mx, my, sahip, altin, ipucu, dugum.contains(i + "." + j));
			}
			x += alan;
		}
		int agacSonu = parcalar.isEmpty() ? ky + Y : torunVar ? y3 + Y : y2 + Y;
		// 3. Ayrıntı + Satın al
		int dy = agacSonu + 5;
		g.fill(px, dy - 2, px + pg, dy - 1, 0x606E5E36);
		int fiyat = fiyat(secili, sahip), tam = kok.get("altin").getAsInt();
		String engel = engel(secili, sahip);
		boolean efs = "efsanevi".equals(tur(kok)) || "donusum".equals(tur(kok));
		EsyaHud.yuvaCiz(g, this.font, px, dy + 1, secili, 1, efs ? EFSANEVI : AltPanel.KENAR_ACIK);
		yaz(g, Ceviri.esyaAdi(secili).getString(), px + Y + 4, dy + 1, pg - Y - 4, efs ? EFSANEVI : 0xFFFFD86A);
		if (!"donusum".equals(tur(kok))) {
			AltPanel.sikke(g, px + Y + 4, dy + 11);
			String f = fiyat < tam ? fiyat + "  (" + tam + ")" : String.valueOf(fiyat);
			yaz(g, f, px + Y + 13, dy + 11, pg - Y - 13, altin >= fiyat ? ALTIN : KIRMIZI);
		}
		alY = alt - 15;
		detayUst = dy + Y + 4;
		detayAlt = alY - 3;
		if (!EsyaHud.durum.hedef().isEmpty()) {
			hedefX = px;
			hedefG = pg;
			hedefY = alY - 17;
			detayAlt = hedefY - 3;
		}
		List<FormattedCharSequence> satir = new ArrayList<>();
		if (engel != null) satir.addAll(this.font.split(Component.literal(engel).withColor(KIRMIZI), pg - 4));
		for (String s : statSatirlari(secili)) satir.addAll(this.font.split(Component.literal(s).withColor(0xFFC8E0C8), pg - 4));
		if (kok.has("aciklama")) satir.addAll(this.font.split(Ceviri.esyaAciklamasi(secili).withColor(0xFFC8C8C8), pg - 4));
		int sigSatir = Math.max(0, (detayAlt - detayUst) / 9);
		detayKaydirma = Math.max(0, Math.min(detayKaydirma, satir.size() - sigSatir));
		for (int i = 0; i < Math.min(sigSatir, satir.size() - detayKaydirma); i++) g.text(this.font, satir.get(detayKaydirma + i), px, detayUst + i * 9, 0xFFFFFFFF, true);
		if (satir.size() > sigSatir) kaydirmaCubugu(g, px + pg - 2, detayUst, sigSatir * 9, detayKaydirma, satir.size() * 9);
		// Satın al düğmesi
		alX = px;
		alG = pg;
		boolean alinir = engel == null && altin >= fiyat && EsyaHud.durum.dukkanda() && !"donusum".equals(tur(kok));
		boolean dUst = icinde(mx, my, alX, alY, alG, 14);
		g.fill(alX, alY, alX + alG, alY + 14, !alinir ? (dUst ? 0xFF4A3030 : 0xFF3A2626) : dUst ? 0xFF3C6A3C : 0xFF2C4A2C);
		g.outline(alX, alY, alG, 14, dUst ? 0xFFFFD86A : alinir ? 0xFF6A8A6A : 0xFF6A4A4A);
		String dugme = kirp(I18n.get("sampiyonlar.dukkan.satin_al", fiyatYazisi(secili, fiyat)), alG - 6);
		g.centeredText(this.font, dugme, alX + alG / 2, alY + 3, alinir ? 0xFFFFFFFF : 0xFFFFA0A0);
		if (hedefG > 0) {
			List<FormattedCharSequence> h = hedefDugmesiCiz(g, mx, my, sahip, altin);
			if (h != null) ipucu = h;
		}
		return ipucu;
	}

	/**
	 * Hedef düğmesi (öne çıkan, altın kenarlı): hedefin simgesi + parası yeten sıradaki parça ve fiyatı; tıklayınca alır
	 * (sunucu yeniden hesaplar). Sağ tık hedefi kaldırır.
	 */
	private List<FormattedCharSequence> hedefDugmesiCiz(GuiGraphicsExtractor g, int mx, int my, List<String> sahip, int altin) {
		String hedef = EsyaHud.durum.hedef();
		String parca = siradaki(sahip, altin);
		boolean alinir = parca != null && EsyaHud.durum.dukkanda();
		boolean ust = icinde(mx, my, hedefX, hedefY, hedefG, 14);
		g.fill(hedefX, hedefY, hedefX + hedefG, hedefY + 14, alinir ? (ust ? 0xFF6A5420 : 0xFF4A3A14) : ust ? 0xFF3A3424 : 0xFF2A261C);
		g.outline(hedefX, hedefY, hedefG, 14, ust ? 0xFFFFE8A0 : alinir ? ALTIN : 0xFF6A5A3A);
		EsyaIkonu.ciz(g, hedef, hedefX + 2, hedefY + 1, 12);
		String tus = SampiyonlarClient.HEDEF_TUSU.getTranslatedKeyMessage().getString();
		String metin = parca == null ? I18n.get("sampiyonlar.dukkan.hedef_dugme_yok", tus)
				: I18n.get("sampiyonlar.dukkan.hedef_dugme", Ceviri.esyaAdi(parca).getString(), String.valueOf(fiyat(parca, sahip)), tus);
		yaz(g, metin, hedefX + 16, hedefY + 3, hedefG - 18, alinir ? 0xFFFFE8A0 : 0xFFA09070);
		if (!ust) return null;
		List<FormattedCharSequence> l = new ArrayList<>();
		l.addAll(this.font.split(Component.translatable("sampiyonlar.dukkan.hedef_secildi", Ceviri.esyaAdi(hedef)).withColor(ALTIN), 200));
		l.addAll(this.font.split(Component.translatable("sampiyonlar.dukkan.hedef_ipucu", tus).withColor(0xFFC8C8C8), 200));
		return l;
	}

	/** Hedefin parası yeten sıradaki parçası (istemcinin ön bilgisi; karar sunucunun) ya da null. */
	private String siradaki(List<String> sahip, int altin) {
		return DukkanKurali.siradakiParca(EsyaHud.durum.hedef(), sahip, altin, id -> engel(id, sahip) == null);
	}

	/** Hedef eşyanın küçük işareti (sol üst köşede altın bayrak). */
	static void hedefIsareti(GuiGraphicsExtractor g, int x, int y) {
		g.fill(x + 1, y + 1, x + 7, y + 5, 0xFF2A2010);
		g.fill(x + 2, y + 2, x + 6, y + 4, ALTIN);
		g.fill(x + 1, y + 1, x + 2, y + 9, 0xFFE8E0C8);
	}

	private void okCiz(GuiGraphicsExtractor g, int x, int y, String ok) {
		g.fill(x, y + 2, x + 7, y + Y - 2, 0xD0101820);
		g.text(this.font, ok, x + 1, y + 5, ALTIN, false);
	}

	private List<FormattedCharSequence> panelSimge(GuiGraphicsExtractor g, String id, int x, int y, int mx, int my, List<String> sahip,
			int altin, List<FormattedCharSequence> ipucu, boolean var) {
		boolean ustunde = icinde(mx, my, x, y, Y, Y);
		int fiyat = fiyat(id, sahip);
		EsyaHud.yuvaCiz(g, this.font, x, y, id, 1, ustunde ? 0xFFFFD86A : id.equals(secili) ? ALTIN : var ? 0xFF50D060 : altin >= fiyat ? 0xFF4A5A4A : 0xFF4A3A3A);
		if (var) g.text(this.font, "✔", x + Y - 6, y - 2, YESIL, true);
		if (id.equals(EsyaHud.durum.hedef())) hedefIsareti(g, x, y);
		panelKutulari.add(new Kutu(id, x, y, Y, Y));
		if (var) panelTikleri.add(panelKutulari.size() - 1);
		return ustunde ? esyaIpucu(id, sahip, altin, true) : ipucu;
	}

	// --- Alt şerit ----------------------------------------------------------------------------------------------

	private int yuvaX(int i) {
		return KENAR + i * BIRIM;
	}

	private int totemX() {
		return yuvaX(Dukkan.yuvaSayisi() + (EsyaHud.gorevYuvasiAcik(EsyaHud.durum) ? 1 : 0)) + 5;
	}

	private int altinX() {
		return totemX() + Y + 8;
	}

	private List<FormattedCharSequence> altCiz(GuiGraphicsExtractor g, int mx, int my, List<String> sahip, EnvanterPayload d) {
		List<FormattedCharSequence> ipucu = null;
		int sy = altY + 4;
		for (int i = 0; i < sahip.size(); i++) {
			int x = yuvaX(i);
			boolean ustunde = icinde(mx, my, x, sy, Y, Y), gorev = i >= Dukkan.yuvaSayisi(); // görev yuvası: yalnız çizme
			String id = sahip.get(i);
			EsyaHud.yuvaCiz(g, this.font, x, sy, id, i < d.adetler().size() ? d.adetler().get(i) : 0,
					id.equals(secili) && !id.isEmpty() ? ALTIN : ustunde ? 0xFFFFD86A : gorev ? 0xFF4A7AB0 : 0xFF3A3A48);
			if (gorev && id.isEmpty() && ustunde) ipucu = new ArrayList<>(this.font.split(Component.translatable("sampiyonlar.dukkan.gorev_yuvasi").withColor(0xFF9AC0F0), 200));
			EsyaHud.beklemeCiz(g, this.font, x, sy, i < d.beklemeler().size() ? d.beklemeler().get(i) : 0,
					i < d.toplamBeklemeler().size() ? d.toplamBeklemeler().get(i) : 0);
			g.text(this.font, EsyaHud.tus(i), x + 1, sy + 1, 0x80FFFFFF, false);
			EsyaHud.yavruSayisi(g, this.font, x + 1, sy + 1, 16, id);
			if (ustunde && !id.isEmpty()) {
				JsonObject e = esya(id);
				double oran = e.has("satis") ? e.get("satis").getAsDouble() : LolVeri.ekonomi().get("satisOrani").getAsDouble();
				ipucu = new ArrayList<>(esyaIpucu(id, sahip, d.altin(), false));
				Component sat;
				if (e.has("yavru")) {
					// Orman yavrusu: ödül sayısı ve neden satılamadığı (LoL V25.09: satılamaz; son evrimde tüketilir)
					int odul = Math.max(0, d.yavru().odul());
					ipucu.addAll(this.font.split(Component.translatable("sampiyonlar.orman.yavru_odul", odul, EsyaHud.yavruHedefi(odul))
							.withColor(0xFF9AE0A0), 200));
					sat = Component.translatable("sampiyonlar.dukkan.yavru_satilamaz", com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.sonEvrimOdulu());
				} else {
					sat = Component.translatable(oran > 0 ? "sampiyonlar.dukkan.ipucu.sat" : "sampiyonlar.dukkan.satilamaz",
							Dukkan.satisAltini(e.get("altin").getAsInt(), oran));
				}
				ipucu.addAll(this.font.split(sat.copy().withColor(0xFFFF9A9A), 200));
			}
		}
		// Totem yuvası (" tuşu); tuş eşyası dükkânda bedava değiştirilir
		int tx = totemX();
		boolean tUst = icinde(mx, my, tx, sy, Y, Y);
		EsyaHud.yuvaCiz(g, this.font, tx, sy, d.totem(), d.totemSarj(), tUst ? 0xFFFFD86A : 0xFF50E070);
		g.text(this.font, EsyaHud.tus(Totemler.YUVA), tx + 1, sy + 1, 0x80FFFFFF, false);
		if (tUst && !d.totem().isEmpty()) ipucu = esyaIpucu(d.totem(), sahip, d.altin(), false);
		// Altın
		int ax = altinX();
		AltPanel.sikke(g, ax, sy + 5);
		yaz(g, String.valueOf(d.altin()), ax + 10, sy + 5, geriAlDugmesi.getX() - 4 - ax - 10, ALTIN);
		// Tek satırlık ipucu: son sunucu mesajı (4 sn), fıskiye dışında uyarı, değilse tıklama kısayolları
		int iy = altY + 23;
		String metin;
		int renk;
		if (!mesaj.isEmpty() && System.currentTimeMillis() - mesajZamani < 4000) {
			metin = mesaj;
			renk = mesajBasarili ? 0xFF7AE07A : KIRMIZI;
		} else if (!d.dukkanda()) {
			metin = I18n.get("sampiyonlar.dukkan.fiskiyeye_don");
			renk = 0xFFFF7A6A;
		} else {
			metin = I18n.get("sampiyonlar.dukkan.alt_ipucu");
			renk = SOLUK;
		}
		yaz(g, metin, KENAR, iy, this.width - 2 * KENAR, renk);
		return ipucu;
	}

	// --- Girdi -------------------------------------------------------------------------------------------------

	/** Satın alma isteği; fıskiyede değilsen, altın yetmiyorsa ya da kural engelliyorsa sunucuya gitmeden söyler. */
	private void al(String id) {
		EnvanterPayload d = EsyaHud.durum;
		if (!d.dukkanda()) {
			mesajGeldi(false, I18n.get("sampiyonlar.dukkan.sadece_fiskiyede"));
			return;
		}
		List<String> sahip = sahip();
		String engel = engel(id, sahip);
		if (engel != null) {
			mesajGeldi(false, engel);
			return;
		}
		int fiyat = fiyat(id, sahip);
		if (d.altin() < fiyat) {
			mesajGeldi(false, I18n.get("sampiyonlar.dukkan.yetersiz_altin", d.altin(), fiyat));
			return;
		}
		ClientPlayNetworking.send(new DukkanPayload(DukkanPayload.AL, id, 0));
	}

	/**
	 * Eşyaya tık: sol tık seçer, aynı eşyaya ikinci sol tık (çift tık) satın alır; sağ tık satın alır ({@link #SAG_CIFT_TIK_MS}
	 * bekleyerek), sağ çift tık hedef eşya yapar/kaldırır. @param panel tarif ağacındaki simge: sağ tık seçimi değiştirmez
	 * (üst eşyanın görünümü kalsın)
	 */
	private void esyaTik(String id, boolean sol, boolean panel) {
		long simdi = System.currentTimeMillis();
		if (!sol) {
			if (!panel) sec(id);
			sonTikId = "";
			if (id.equals(bekleyenAl) && simdi - bekleyenZaman < SAG_CIFT_TIK_MS) {
				bekleyenAl = "";
				hedefSec(id);
			} else {
				if (!bekleyenAl.isEmpty()) al(bekleyenAl); // başka eşyaya sağ tık: öncekini beklemeden al
				bekleyenAl = id;
				bekleyenZaman = simdi;
			}
			return;
		}
		boolean cift = id.equals(sonTikId) && simdi - sonTikZaman < CIFT_TIK_MS;
		sec(id);
		if (cift) {
			al(id);
			sonTikId = "";
		} else {
			sonTikId = id;
			sonTikZaman = simdi;
		}
	}

	/** Bekleyen sağ tık satın alması süresini doldurunca gönderilir. */
	@Override
	public void tick() {
		super.tick();
		if (!bekleyenAl.isEmpty() && System.currentTimeMillis() - bekleyenZaman >= SAG_CIFT_TIK_MS) {
			String id = bekleyenAl;
			bekleyenAl = "";
			al(id);
		}
	}

	@Override
	public void removed() {
		if (!bekleyenAl.isEmpty()) al(bekleyenAl); // ekran kapanırken bekleyen sağ tık kaybolmasın
		bekleyenAl = "";
		alt = false;
		ctrl = false;
		super.removed();
	}

	/** Hedef eşya seç/kaldır (sunucu tutar; aynı eşya kaldırır). */
	private static void hedefSec(String id) {
		if (!id.equals(EsyaHud.durum.hedef()) && !DukkanKurali.hedefOlabilir(id)) {
			mesajGeldi(false, I18n.get("sampiyonlar.dukkan.hedef_olamaz"));
			return;
		}
		if (ClientPlayNetworking.canSend(DukkanPayload.TYPE)) ClientPlayNetworking.send(new DukkanPayload(DukkanPayload.HEDEF, id, 0));
	}

	/**
	 * Hedefin sıradaki parçasını al (H tuşu ya da hedef düğmesi; dükkân kapalıyken de: üsteyken ya da ölüyken). Sunucu
	 * yeniden hesaplar; burada yalnız açık nedenler (hedef yok, fıskiyede değil) sunucuya gitmeden söylenir.
	 */
	public static void hedefParcasiAl() {
		EnvanterPayload d = EsyaHud.durum;
		var mc = net.minecraft.client.Minecraft.getInstance();
		String hata = d.hedef().isEmpty() ? "sampiyonlar.dukkan.hedef_yok" : !d.dukkanda() ? "sampiyonlar.dukkan.sadece_fiskiyede" : null;
		if (hata != null) {
			mesajGeldi(false, I18n.get(hata));
			if (!(mc.gui.screen() instanceof DukkanEkrani) && mc.player != null) {
				mc.player.sendOverlayMessage(Component.translatable(hata).withColor(KIRMIZI));
			}
			return;
		}
		if (ClientPlayNetworking.canSend(DukkanPayload.TYPE)) ClientPlayNetworking.send(new DukkanPayload(DukkanPayload.HEDEF_AL, "", 0));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean ciftTik) {
		double mx = e.x(), my = e.y();
		boolean sol = e.button() == InputConstants.MOUSE_BUTTON_LEFT, sag = e.button() == InputConstants.MOUSE_BUTTON_RIGHT;
		// Arama kutusunun dışına tıklayınca odak kalkar (P ve kısayollar yeniden çalışsın)
		if (arama != null && arama.isFocused() && !arama.isMouseOver(mx, my)) {
			arama.setFocused(false);
			setFocused(null);
		}
		if (super.mouseClicked(e, ciftTik)) return true;
		if (!sol && !sag) return false;
		for (int i = 0; i < 3; i++) {
			if (sol && icinde(mx, my, sekmeX[i], UST_Y, sekmeX[i + 1] - 2 - sekmeX[i], SEKME_H)) {
				sekmeSec(i);
				return true;
			}
			if (i < 2 && sol && icinde(mx, my, gorunumX + i * 15, UST_Y, 14, SEKME_H)) {
				listeGorunumu = i == 1;
				yenile();
				return true;
			}
		}
		if (sekme == SETLER && sol && icinde(mx, my, listeX, listeY, listeG, 18)) {
			int y = listeY + 1;
			if (setYeniG > 0 && icinde(mx, my, setYeniX, y, setYeniG, 15)) {
				Champion c = oynanan();
				minecraft.gui.setScreen(new EsyaSetiEkrani(this, null, c != null ? c.id() : EsyaSetleri.TUM_SAMPIYONLAR));
				return true;
			}
			if (setDuzenleG > 0 && icinde(mx, my, setDuzenleX, y, setDuzenleG, 15)) {
				EsyaSetleri.SetKaydi sec = aktifSet();
				Champion c = oynanan();
				minecraft.gui.setScreen(new EsyaSetiEkrani(this, sec != null ? sec.id() : null, c != null ? c.id() : EsyaSetleri.TUM_SAMPIYONLAR));
				return true;
			}
			List<EsyaSetleri.SetKaydi> setler = uygunSetler();
			if (setler.size() > 1) {
				int cur = 0;
				for (int i = 0; i < setler.size(); i++) if (setler.get(i).id().equals(seciliSetId)) cur = i;
				if (icinde(mx, my, setOncekiX, y, 12, 15)) {
					seciliSetId = setler.get((cur - 1 + setler.size()) % setler.size()).id();
					kaydirma = 0;
					yenile();
					return true;
				}
				if (icinde(mx, my, setSonrakiX, y, 12, 15)) {
					seciliSetId = setler.get((cur + 1) % setler.size()).id();
					kaydirma = 0;
					yenile();
					return true;
				}
			}
			return true;
		}
		boolean altTik = sol && altBasili(e);
		if (filtreG > 0 && sol && icinde(mx, my, KENAR, listeY, filtreG, altY - 4 - listeY)) {
			int oy = listeY - (int) filtreKaydirma;
			for (Satir s : filtreSatirlari) {
				if (my < oy + s.y() || my >= oy + s.y() + SATIR) continue;
				if (s.grup().equals("baslik")) {
					if (s.ad().equals("statlar")) suzgecleriTemizle();
				} else {
					suzgecDegistir(s.grup(), s.ad());
				}
				return true;
			}
			return true;
		}
		int ly = icerikListeY(), lh = icerikListeH();
		if (icinde(mx, my, listeX, ly, listeG, lh)) {
			int oy = ly - (int) kaydirma;
			for (Kutu k : kutular) {
				if (!k.icinde(mx, my, listeX, oy)) continue;
				if (altTik) PingIstemci.durumGonder(DurumPingPayload.ESYA, 0, k.id());
				else esyaTik(k.id(), sol, false);
				return true;
			}
			return true;
		}
		if (alG > 0 && sol && icinde(mx, my, alX, alY, alG, 14)) {
			if (altTik) PingIstemci.durumGonder(DurumPingPayload.ESYA, 0, secili);
			else al(secili);
			return true;
		}
		if (hedefG > 0 && icinde(mx, my, hedefX, hedefY, hedefG, 14)) {
			if (altTik) PingIstemci.durumGonder(DurumPingPayload.ESYA, 0, EsyaHud.durum.hedef());
			else if (sol) hedefParcasiAl();
			else hedefSec(EsyaHud.durum.hedef()); // sağ tık: hedefi kaldır
			return true;
		}
		for (Kutu k : panelKutulari) {
			if (!k.icinde(mx, my, 0, 0)) continue;
			if (altTik) PingIstemci.durumGonder(DurumPingPayload.ESYA, 0, k.id());
			else esyaTik(k.id(), sol, true); // panel: sağ tık görünümü değiştirmez
			return true;
		}
		int sy = altY + 4;
		List<String> sahip = sahip();
		for (int i = 0; i < sahip.size(); i++) {
			if (!icinde(mx, my, yuvaX(i), sy, Y, Y)) continue;
			if (altTik && !sahip.get(i).isEmpty()) PingIstemci.durumGonder(DurumPingPayload.ESYA, 0, sahip.get(i));
			else if (sag) ClientPlayNetworking.send(new DukkanPayload(DukkanPayload.SAT, "", i));
			else if (!sahip.get(i).isEmpty()) sec(sahip.get(i));
			return true;
		}
		if (sol && icinde(mx, my, totemX(), sy, Y, Y) && !EsyaHud.durum.totem().isEmpty()) {
			if (altTik) PingIstemci.durumGonder(DurumPingPayload.ESYA, 0, EsyaHud.durum.totem());
			else sec(EsyaHud.durum.totem());
			return true;
		}
		return false;
	}

	private void suzgecDegistir(String grup, String ad) {
		Set<String> s = grup.equals("stat") ? STAT_SECIM : TUR_SECIM;
		if (!s.remove(ad)) s.add(ad);
		kaydirma = 0;
		yenile();
	}

	private void suzgecleriTemizle() {
		STAT_SECIM.clear();
		TUR_SECIM.clear();
		kaydirma = 0;
		yenile();
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		int yon = sy > 0 ? -1 : sy < 0 ? 1 : 0;
		if (icinde(mx, my, listeX, listeY, listeG, listeH)) {
			kaydirma = Math.max(0, Math.min(maksKaydirma(), kaydirma - sy * 20));
		} else if (filtreG > 0 && icinde(mx, my, KENAR, listeY, filtreG + 3, altY - 4 - listeY)) {
			filtreKaydirma = Math.max(0, Math.min(Math.max(0, filtreH - (altY - 4 - listeY)), filtreKaydirma - sy * 12));
		} else if (ustSatirY >= 0 && icinde(mx, my, panelX, ustSatirY, panelG, Y)) {
			ustKaydirma += yon; // panelCiz sınırlar
		} else if (detayUst >= 0 && icinde(mx, my, panelX, detayUst, panelG, detayAlt - detayUst)) {
			detayKaydirma = Math.max(0, detayKaydirma + yon);
		}
		return true;
	}

	/** Ctrl / Alt basılı mı (olayın değiştiricisi yoksa da; ör. bazı klavye düzenleri ve test girdisi). */
	private boolean ctrl, alt;

	private static boolean ctrlTusu(KeyEvent e) {
		return e.key() == InputConstants.KEY_LCONTROL || e.key() == InputConstants.KEY_RCONTROL;
	}

	private static boolean altTusu(KeyEvent e) {
		return e.key() == InputConstants.KEY_LALT || e.key() == InputConstants.KEY_RALT;
	}

	private boolean altBasili(MouseButtonEvent e) {
		return alt || e.hasAltDown() || (minecraft != null && minecraft.hasAltDown());
	}

	@Override
	public boolean keyReleased(KeyEvent e) {
		if (ctrlTusu(e)) ctrl = false;
		if (altTusu(e)) alt = false;
		return super.keyReleased(e);
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (ctrlTusu(e)) ctrl = true;
		if (altTusu(e)) alt = true;
		boolean odak = arama != null && arama.isFocused();
		if (e.isEscape()) {
			// Esc önce aramayı temizler (odak da kalkar: sonraki P dükkânı kapatır), sonra kapatır
			if (!aramaMetni.isEmpty() || odak) {
				arama.setValue("");
				arama.setFocused(false);
				setFocused(null);
				return true;
			}
			onClose();
			return true;
		}
		if ((e.hasControlDown() || ctrl) && (e.key() == InputConstants.KEY_L || e.isConfirmation())) {
			setFocused(arama);
			arama.setFocused(true);
			return true;
		}
		if (odak) {
			super.keyPressed(e);
			return true; // arama yazılırken P ve diğer tuşlar dükkânı etkilemez
		}
		if (SampiyonlarClient.HEDEF_TUSU.matches(e)) {
			TusOku.basiliSay(SampiyonlarClient.HEDEF_TUSU); // ekran kapanınca aynı basış yeniden sayılmasın
			hedefParcasiAl();
			return true;
		}
		if (SampiyonlarClient.DUKKAN_TUSU.matches(e)) {
			TusOku.basiliSay(SampiyonlarClient.DUKKAN_TUSU); // bırakılmadan dükkân yeniden açılmasın
			onClose();
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// --- Testler için (koordinatlar pencere pikseli) ---------------------------------------------------------

	private static DukkanEkrani acik(net.minecraft.client.Minecraft mc) {
		return mc.gui.screen() instanceof DukkanEkrani d ? d : null;
	}

	private static int[] piksel(net.minecraft.client.Minecraft mc, double x, double y) {
		double o = mc.getWindow().getGuiScale();
		return new int[] {(int) (x * o), (int) (y * o)};
	}

	/** Testler için: varsayılan tercihler (Önerilen, ızgara, süzgeçsiz). */
	public static void varsayilan() {
		sekme = ONERILEN;
		listeGorunumu = false;
		STAT_SECIM.clear();
		TUR_SECIM.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kanca("DukkanEkrani.tercihler", DukkanEkrani::varsayilan); } // sıfırlama defteri (yalnız testler)

	/** Testler için: "Geri al" düğmesinin ortası (pencere pikseli) ve etkin mi (1/0). */
	public static int[] geriAlDugmesi(net.minecraft.client.Minecraft mc) {
		DukkanEkrani d = acik(mc);
		if (d == null || d.geriAlDugmesi == null) return new int[] {-1, -1, 0};
		Button b = d.geriAlDugmesi;
		int[] p = piksel(mc, b.getX() + b.getWidth() / 2.0, b.getY() + b.getHeight() / 2.0);
		return new int[] {p[0], p[1], b.active ? 1 : 0};
	}

	/** Testler için: kendi eşya yuvasının ortası (pencere pikseli). */
	public static int[] yuvaKonumu(net.minecraft.client.Minecraft mc, int yuva) {
		DukkanEkrani d = acik(mc);
		return d == null ? new int[] {-1, -1} : piksel(mc, d.yuvaX(yuva) + Y / 2.0, d.altY + 4 + Y / 2.0);
	}

	/** Testler için: paneldeki n. tıklanabilir simgenin eşyası ve ortası (pencere pikseli). */
	public static String panelSimgesi(net.minecraft.client.Minecraft mc, int n, int[] konum) {
		DukkanEkrani d = acik(mc);
		if (d == null || n < 0 || n >= d.panelKutulari.size()) return "";
		Kutu k = d.panelKutulari.get(n);
		int[] p = piksel(mc, k.x() + Y / 2.0, k.y() + Y / 2.0);
		konum[0] = p[0];
		konum[1] = p[1];
		return k.id();
	}

	/** Testler için: tarif panelinde tik çizilen simgelerin sırası ({@link #panelSimgesi} indisleri). */
	public static List<Integer> panelTikleri(net.minecraft.client.Minecraft mc) {
		DukkanEkrani d = acik(mc);
		return d == null ? List.of() : new ArrayList<>(d.panelTikleri);
	}

	/** Testler için: hedef düğmesinin ortası (pencere pikseli; yoksa {-1, -1}). */
	public static int[] hedefDugmesi(net.minecraft.client.Minecraft mc) {
		DukkanEkrani d = acik(mc);
		return d == null || d.hedefG == 0 ? new int[] {-1, -1} : piksel(mc, d.hedefX + d.hedefG / 2.0, d.hedefY + 7);
	}

	/** Testler için: istemcinin hesapladığı hedefin sıradaki parçası (yoksa boş). */
	public static String siradakiParca(net.minecraft.client.Minecraft mc) {
		DukkanEkrani d = acik(mc);
		String s = d == null ? null : d.siradaki(sahip(), EsyaHud.durum.altin());
		return s == null ? "" : s;
	}

	/** Testler için: seçili eşya (sağ panelde ayrıntısı gösterilen; yoksa boş). */
	public static String secili(net.minecraft.client.Minecraft mc) {
		DukkanEkrani d = acik(mc);
		return d == null ? "" : d.secili;
	}

	/** Testler için: "Satın al" düğmesinin ortası (pencere pikseli). */
	public static int[] alDugmesi(net.minecraft.client.Minecraft mc) {
		DukkanEkrani d = acik(mc);
		return d == null || d.alG == 0 ? new int[] {-1, -1} : piksel(mc, d.alX + d.alG / 2.0, d.alY + 7);
	}

	/** Testler için: eşyanın üst eşya sayısı. */
	public static int ustEsyaSayisi(String id) {
		return ustEsyalar(id).size();
	}

	/** Testler için: panelde çizilen simge sayısı (dönüşür satırının görünenleri + tarif ağacı). */
	public static int panelSimgeSayisi(net.minecraft.client.Minecraft mc) {
		DukkanEkrani d = acik(mc);
		return d == null ? 0 : d.panelKutulari.size();
	}

	/** Testler için: son dükkan mesajı. */
	public static String sonMesaj() {
		return mesaj;
	}

	/** Testler için: açık dükkanda sekme değiştir ({@link #ONERILEN} / {@link #TUM}). */
	public static void sekmeSec(net.minecraft.client.Minecraft mc, int s) {
		DukkanEkrani d = acik(mc);
		if (d != null) d.sekmeSec(s);
		else sekme = s;
	}

	public static int sekme() {
		return sekme;
	}

	/** Testler için: ızgara (false) / liste (true). */
	public static void gorunumSec(net.minecraft.client.Minecraft mc, boolean liste) {
		listeGorunumu = liste;
		DukkanEkrani d = acik(mc);
		if (d != null) d.yenile();
	}

	public static boolean listeGorunumu() {
		return listeGorunumu;
	}

	/** Testler için: görünüm düğmesinin (0 ızgara, 1 liste) ya da sekmenin ortası (pencere pikseli). */
	public static int[] dugmeKonumu(net.minecraft.client.Minecraft mc, String ne) {
		DukkanEkrani d = acik(mc);
		if (d == null) return new int[] {-1, -1};
		return switch (ne) {
			case "izgara" -> piksel(mc, d.gorunumX + 7, UST_Y + 7);
			case "liste" -> piksel(mc, d.gorunumX + 22, UST_Y + 7);
			case "onerilen" -> piksel(mc, (d.sekmeX[0] + d.sekmeX[1]) / 2.0, UST_Y + 7);
			case "tum" -> piksel(mc, (d.sekmeX[1] + d.sekmeX[2]) / 2.0, UST_Y + 7);
			case "setler" -> piksel(mc, (d.sekmeX[2] + d.sekmeX[3]) / 2.0, UST_Y + 7);
			case "yeni_set" -> d.setYeniG > 0 ? piksel(mc, d.setYeniX + d.setYeniG / 2.0, d.listeY + 8) : new int[] {-1, -1};
			case "duzenle_set" -> d.setDuzenleG > 0 ? piksel(mc, d.setDuzenleX + d.setDuzenleG / 2.0, d.listeY + 8) : new int[] {-1, -1};
			case "set_onceki" -> piksel(mc, d.setOncekiX + 6, d.listeY + 8);
			case "set_sonraki" -> piksel(mc, d.setSonrakiX + 6, d.listeY + 8);
			default -> new int[] {-1, -1};
		};
	}

	/** Testler için: süzgeç satırının ortası (pencere pikseli; "statlar" başlığı = Temizle); görünür değilse kaydırır. */
	public static int[] suzgecKonumu(net.minecraft.client.Minecraft mc, String ad) {
		DukkanEkrani d = acik(mc);
		if (d == null) return new int[] {-1, -1};
		for (Satir s : d.filtreSatirlari) {
			if (!s.ad().equals(ad)) continue;
			int alan = d.altY - 4 - d.listeY;
			if (s.y() < d.filtreKaydirma || s.y() + SATIR > d.filtreKaydirma + alan) {
				d.filtreKaydirma = Math.max(0, Math.min(Math.max(0, d.filtreH - alan), s.y() - alan / 2.0));
			}
			int y = d.listeY - (int) d.filtreKaydirma + s.y() + SATIR / 2;
			if (s.grup().equals("baslik")) {
				String tm = I18n.get("sampiyonlar.dukkan.suzgec.temizle");
				return piksel(mc, KENAR + d.filtreG - 3 - d.font.width(tm) / 2.0, y);
			}
			return piksel(mc, KENAR + 20, y);
		}
		return new int[] {-1, -1};
	}

	/** Testler için: süzgeci aç/kapat (grup "stat" ya da "tur"). */
	public static void suzgecDegistir(net.minecraft.client.Minecraft mc, String grup, String ad) {
		DukkanEkrani d = acik(mc);
		if (d != null) d.suzgecDegistir(grup, ad);
	}

	/** Testler için: süzgeç anahtarları ("stat:zirh", "tur:tur.efsanevi"). */
	public static List<String> suzgecler(net.minecraft.client.Minecraft mc) {
		List<String> l = new ArrayList<>();
		DukkanEkrani d = acik(mc);
		if (d != null) for (Satir s : d.filtreSatirlari) if (!s.grup().equals("baslik")) l.add(s.grup() + ":" + s.ad());
		return l;
	}

	/** Testler için: arama kutusunun ortası (pencere pikseli), odakta mı (1/0). */
	public static int[] aramaKutusu(net.minecraft.client.Minecraft mc) {
		DukkanEkrani d = acik(mc);
		if (d == null || d.arama == null) return new int[] {-1, -1, 0};
		int[] p = piksel(mc, d.arama.getX() + d.arama.getWidth() / 2.0, d.arama.getY() + d.arama.getHeight() / 2.0);
		return new int[] {p[0], p[1], d.arama.isFocused() ? 1 : 0};
	}

	public static String aramaMetni(net.minecraft.client.Minecraft mc) {
		DukkanEkrani d = acik(mc);
		return d == null ? "" : d.aramaMetni;
	}

	/** Testler için: açık sekmedeki eşyalar (bütün bölümler, gösterim sırasıyla; kaydırmayla gizlenenler dahil). */
	public static List<String> listeIdleri(net.minecraft.client.Minecraft mc) {
		List<String> l = new ArrayList<>();
		DukkanEkrani d = acik(mc);
		if (d != null) for (Kutu k : d.kutular) l.add(k.id());
		return l;
	}

	/** Testler için: bölüm (çeviri anahtarı) → eşyalar. */
	public static Map<String, List<String>> bolumler(net.minecraft.client.Minecraft mc) {
		DukkanEkrani d = acik(mc);
		return d == null ? Map.of() : new LinkedHashMap<>(d.bolumIcerik);
	}

	/** Testler için: Önerilen sekmesinin türü (rol). */
	public static String oneriTuru(net.minecraft.client.Minecraft mc) {
		DukkanEkrani d = acik(mc);
		return d == null ? "" : Oneriler.tur(d.oynanan(), d.rol());
	}

	/** Testler için: eşyanın alınamama nedeni (ekranın gösterdiği; yoksa boş). */
	public static String engel(net.minecraft.client.Minecraft mc, String id) {
		DukkanEkrani d = acik(mc);
		if (d == null) return "";
		String e = d.engel(id, sahip());
		return e == null ? "" : e;
	}

	/** Testler için: eşya kutusunun ortası (pencere pikseli); listede görünmüyorsa oraya kaydırır; yoksa {-1, -1}. */
	public static int[] konum(net.minecraft.client.Minecraft mc, String id) {
		DukkanEkrani d = acik(mc);
		if (d == null) return new int[] {-1, -1};
		int ly = d.icerikListeY(), lh = d.icerikListeH();
		for (Kutu k : d.kutular) {
			if (!k.id().equals(id)) continue;
			if (k.y() < d.kaydirma || k.y() + k.h() > d.kaydirma + lh) {
				d.kaydirma = Math.max(0, Math.min(d.maksKaydirma(), k.y() - lh / 2.0));
			}
			return piksel(mc, d.listeX + k.x() + k.w() / 2.0, ly - (int) d.kaydirma + k.y() + Math.min(k.h(), Y) / 2.0 + 1);
		}
		return new int[] {-1, -1};
	}

	/** Testler için: yerleşim denetimi; ana bölgeler pencerenin içinde ve birbirine binmiyor mu (sorunlar; boş = iyi). */
	public static List<String> yerlesimSorunlari(net.minecraft.client.Minecraft mc) {
		List<String> l = new ArrayList<>();
		DukkanEkrani d = acik(mc);
		if (d == null) return List.of("dükkân açık değil");
		Map<String, int[]> b = new LinkedHashMap<>();
		b.put("sekmeler", new int[] {d.sekmeX[0], UST_Y, d.sekmeX[3] - 2, UST_Y + SEKME_H});
		b.put("arama", new int[] {d.arama.getX(), d.arama.getY(), d.arama.getX() + d.arama.getWidth(), d.arama.getY() + d.arama.getHeight()});
		b.put("gorunum", new int[] {d.gorunumX, UST_Y, d.gorunumX + 29, UST_Y + SEKME_H});
		if (d.filtreG > 0) b.put("suzgec", new int[] {KENAR, d.listeY, KENAR + d.filtreG + 3, d.altY - 4});
		b.put("liste", new int[] {d.listeX, d.listeY, d.listeX + d.listeG, d.listeY + d.listeH});
		b.put("panel", new int[] {d.panelX, UST_Y, d.panelX + d.panelG, d.altY - 4});
		int altinSon = d.altinX() + 10 + d.font.width(String.valueOf(EsyaHud.durum.altin()));
		b.put("yuvalar+altin", new int[] {KENAR, d.altY + 4, altinSon, d.altY + 4 + Y});
		Button g = d.geriAlDugmesi, k = d.kapatDugmesi;
		b.put("geri_al", new int[] {g.getX(), g.getY(), g.getX() + g.getWidth(), g.getY() + g.getHeight()});
		b.put("kapat", new int[] {k.getX(), k.getY(), k.getX() + k.getWidth(), k.getY() + k.getHeight()});
		b.put("ipucu_satiri", new int[] {KENAR, d.altY + 23, d.width - KENAR, d.altY + 32});
		List<String> adlar = new ArrayList<>(b.keySet());
		for (int i = 0; i < adlar.size(); i++) {
			int[] r = b.get(adlar.get(i));
			if (r[0] < 0 || r[1] < 0 || r[2] > d.width || r[3] > d.height || r[2] <= r[0]) l.add(adlar.get(i) + " pencere dışında " + Arrays.toString(r));
			for (int j = i + 1; j < adlar.size(); j++) {
				int[] s = b.get(adlar.get(j));
				if (r[0] < s[2] && s[0] < r[2] && r[1] < s[3] && s[1] < r[3]) l.add(adlar.get(i) + " ∩ " + adlar.get(j));
			}
		}
		// Panel içi: ayrıntı alanı tarif ağacının altında, Satın al düğmesinin üstünde kalmalı
		if (d.detayUst >= 0 && d.detayAlt < d.detayUst) l.add("panel: ayrıntı alanı negatif (" + d.detayUst + ">" + d.detayAlt + ")");
		return l;
	}
}
