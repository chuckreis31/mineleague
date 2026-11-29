package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.OyuncuCikisi;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/**
 * Maçta düşüp geri gelen oyuncu kaldığı yerden devam eder (kullanıcı, 15 Kasım 2026: "atılıp geri girince 18. seviye,
 * hotbar açık, her şey gitti").
 * <p>Maç durumunun yerleri: {@link Mac} istatistiği (takım, skor, altın, eşyalar, ölüm süresi) zaten UUID ile tutulur;
 * {@link AbilityManager} durumu (seviye, TP, dereceler, mana, eşya bonusları, beklemeler) artık çıkışta silinmez;
 * sihirdar büyüleri UUID ile; seçili şampiyon ve takım (scoreboard) kalıcıdır. Kaybolan tek şey öznitelik
 * değiştiricileridir (geçici, oyuncu verisine yazılmaz): vanilla can üst sınırı 20'ye düşünce can oranı da gider. Bu
 * yüzden çıkışta can oranı saklanır, girişte öznitelikler uygulanıp geri yüklenir. HUD'lar periyodik paketlerle
 * (maç, envanter, stat, büyü, sis, minimap) kendiliğinden gelir; yetenek HUD'unun "son gönderilen" önbelleği çıkışta silinir.
 * <p>Uzun süre gelmeyen oyuncu: LoL'deki gibi maç onu bekler — durumu maç bitene kadar saklanır, yeniden doğma
 * süresi ve pasif altın çevrimdışıyken de işler (geri gelince üste doğmuş olur). Maç biterken çevrimdışı olan
 * oyuncunun maç durumu atılır; girince maç dışı (kum havuzu) olur, oyun modu maç öncesine döner.
 * <p>Canlıyken kopan katılımcının bedeni sahada kalır: hasar almadan, hedef alınmadan üsse yürür ({@link DusenBeden});
 * geri gelen oyuncu bedenin yerinden devam eder (kaldığı yerde değil; Ar-Ge 15 F23, kullanıcı kararı 21 Kasım 2026).
 * <p>Seçimde düşen: seçim sürüyorsa seçim ekranı yeniden açılır; maç onsuz başladıysa girişte maç başı hazırlığını
 * alır ({@link Mac#gecKatil}: seviye 1, kilitlediği / ön seçimi ya da rastgele şampiyon, üs).
 */
public final class YenidenBaglanma {
	/** Çevrimdışı maç oyuncusu → çıkarkenki can oranı. */
	private static final Map<UUID, Float> CAN_ORANI = new HashMap<>();
	/** Maç biterken çevrimdışı olan oyuncu → maç öncesi oyun modu (girişte geri verilir). */
	private static final Map<UUID, GameType> MAC_SONU = new HashMap<>();

	private YenidenBaglanma() {}

	static void init() {
		// Sunucu iş parçacığında, oyuncu henüz dünyadayken (DISCONNECT ağ iş parçacığında gelir: beden orada eklenemez)
		OyuncuCikisi.dinle("yeniden bağlanma", p -> {
			if (Mac.mactaMi(p) && !Mac.oluMu(p)) CAN_ORANI.put(p.getUUID(), p.getHealth() / Math.max(1, p.getMaxHealth()));
			DusenBeden.birak(p); // canlı katılımcının bedeni sahada kalır, hasar almadan üsse yürür (F23)
		});
		// Oyuncu dünyaya tam yerleştikten sonra (JOIN yerleştirmeden önce çalışır; macSonuGeldi boyut değiştirebilir)
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer p = handler.getPlayer();
			VadiBoyutu.girisSonrasi(() -> {
				if (!p.isRemoved() && !p.hasDisconnected()) geldi(p);
			});
		});
	}

	/** Giriş sonrası iş (JOIN bir sonraki tick çağırır; testler sunucu duruşu sonrası girişi doğrudan dener). */
	public static void geldi(ServerPlayer p) {
		GameType eski = MAC_SONU.remove(p.getUUID());
		if (eski != null && !Mac.mactaMi(p)) {
			macSonuGeldi(p, eski);
			return;
		}
		Float oran = CAN_ORANI.remove(p.getUUID());
		DusenBeden.Yer beden = DusenBeden.geldi(p.getUUID()); // bedeni kalkar (maç bittiyse zaten yoktur)
		// Seçimde düştü, seçim sürüyor: seçim ekranı yeniden açılır (durum paketleri zaten periyodik)
		if (Mac.secimde(p)) {
			com.kuzencraft.sampiyonlar.network.ModNetworking.ekranAc(p);
			return;
		}
		// Seçimde düştü, maç onsuz başladı: maç başı hazırlığı şimdi (seviye 1, başlangıç altını, şampiyon, üs; H2)
		if (Mac.gecKatil(p)) return;
		Mac.Istatistik s = Mac.istatistik(p);
		if (!Mac.mactaMi(p) || s == null) {
			// Sunucu maç sürerken kapanmış (bellekteki maç gitti): maç öncesi oyun modu oyuncu verisinden geri gelir (M4).
			// Ayrı boyuttaki maçta VadiBoyutu.don zaten döndürdü; ana dünyadaki haritada ölü/izleyici olan üsse konur.
			boolean izleyici = p.isSpectator();
			if (Mac.oncekiModaDon(p) && izleyici) Mac.usseIsinla(p);
			return;
		}
		// Takım scoreboard'da kalıcı; yine de komutla vb. değiştiyse maçtaki takımına döner
		if (!s.takim.equals(Takimlar.takimi(p))) Takimlar.katil(p, s.takim);
		// Bedeni sahada yürüdü: oyuncu bedenin olduğu yerden (üsse vardıysa üsten) devam eder. Beden fiziksiz yürür, aşamadığı
		// basamağın içinden geçer: oyuncu bedenin tam yerine değil, oradaki güvenli yüksekliğe konur (G3-8: "yerin içine girdik")
		if (beden != null && !Mac.oluMu(p) && !p.isSpectator()) {
			ServerLevel bl = p.level().getServer().getLevel(beden.boyut());
			net.minecraft.world.phys.Vec3 k = beden.konum();
			if (bl != null) k = new net.minecraft.world.phys.Vec3(k.x, VadiNoktalari.oyuncuY(bl, k.x, k.y, k.z), k.z);
			if (bl == p.level()) Hareket.yerlestir(p, k);
			else if (bl != null) p.teleportTo(bl, k.x, k.y, k.z, java.util.Set.of(), beden.yaw(), p.getXRot(), true);
			p.setYRot(beden.yaw());
			p.resetFallDistance();
		}
		PlayerState ps = AbilityManager.durum(p);
		if (ps != null && ps.statlar != null) {
			StatMotoru.uygula(p, ps.statlar); // can üst sınırı ve hız (geçici değiştiriciler oyuncu verisinde yoktu)
			if (oran != null && !Mac.oluMu(p)) p.setHealth(Math.max(1, p.getMaxHealth() * oran));
		}
		Dukkan.gonder(p);
		SihirdarBuyuleri.gonder(p);
		p.sendSystemMessage((Mac.oluMu(p) ? Component.translatable("sampiyonlar.mac.geri_dondun_olu", (s.oluSure + 19) / 20)
				: Component.translatable("sampiyonlar.mac.geri_dondun"))
				.withStyle(ChatFormatting.GREEN));
	}

	/** Maç biterken çevrimdışıydı: maç dışı duruma döner (Mac.sifirla'nın çevrimiçilere yaptığı). */
	private static void macSonuGeldi(ServerPlayer p, GameType eski) {
		SihirdarBuyuleri.macSonu(p);
		p.removeAttached(Mac.ONCEKI_MOD); // oyun modu aşağıda geri veriliyor
		boolean donduruldu = VadiBoyutu.don(p); // farklı boyuttaki maç: maç öncesi yerine ve oyun moduna
		if (!donduruldu) {
			if (p.isSpectator()) Mac.usseIsinla(p);
			p.setGameMode(eski == GameType.SPECTATOR ? GameType.SURVIVAL : eski);
		}
		p.setHealth(p.getMaxHealth());
		Dukkan.gonder(p);
	}

	/** Mac.sifirla: maç biterken çevrimdışı olan katılımcı. */
	static void macBittiCevrimdisi(UUID oyuncu, GameType eskiMod) {
		CAN_ORANI.remove(oyuncu);
		AbilityManager.durumuAt(oyuncu);
		MAC_SONU.put(oyuncu, eskiMod);
	}

	/** Sunucu kapanırken (bellekteki maç da gider). */
	static void temizle() {
		CAN_ORANI.clear();
		MAC_SONU.clear();
	}

	static { MacDurumu.sunucuDurunca("YenidenBaglanma", YenidenBaglanma::temizle); } // sıfırlama defteri
}
