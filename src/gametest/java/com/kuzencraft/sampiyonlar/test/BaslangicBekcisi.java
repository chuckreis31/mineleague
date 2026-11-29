package com.kuzencraft.sampiyonlar.test;

import net.fabricmc.api.ClientModInitializer;

/**
 * Test koşusunun açılış bekçisi (Ar-Ge 15 İ4). Fabric'in istemci test çerçevesi yük altında açılışta kilitlenebiliyor:
 * çizim iş parçacığı {@code postRunTasks}'ta semaforu, test iş parçacığı {@code ThreadingImpl.enterPhase}'te fazı bekler,
 * hiçbir test başlamaz ve süreç sonsuza dek açık kalır (21 Kasım 2026, 10 iş parçacıklı yapay yükte görüldü; paralel
 * testte "parça test koşmadan kapandı"nın akrabası). Makine geneli test kilidi varken asılı kalan bir koşu bütün
 * oturumları bekletir: {@link TumTestler} {@link #SURE_SN} saniyede başlamadıysa süreç açıklamayla kapanır
 * ({@code paralel_test.py} parçayı bir kez yeniden başlatır; gradle koşusu hata verir, yeniden koşulur).
 * Süre {@code -Dsampiyonlar.baslangicBekcisi=<sn>} ile değişir (0 = kapalı).
 */
public final class BaslangicBekcisi implements ClientModInitializer {
	static final int SURE_SN = Integer.getInteger("sampiyonlar.baslangicBekcisi", 300);
	/** {@link TumTestler#runTest} başladı. */
	static volatile boolean basladi;

	@Override
	public void onInitializeClient() {
		if (SURE_SN <= 0) return;
		Thread t = new Thread(() -> {
			long son = System.currentTimeMillis() + SURE_SN * 1000L;
			while (!basladi && System.currentTimeMillis() < son) {
				try {
					Thread.sleep(1000);
				} catch (InterruptedException e) {
					return;
				}
			}
			if (basladi) return;
			System.out.println("[TESTLER] !!! test iş parçacığı " + SURE_SN + " sn'dir başlamadı (Fabric test çerçevesi açılışta "
					+ "kilitlendi: ThreadingImpl fazı / postRunTasks semaforu). Süreç kapatılıyor; yeniden koş.");
			System.out.flush();
			Runtime.getRuntime().halt(3);
		}, "Test baslangic bekcisi");
		t.setDaemon(true);
		t.start();
	}
}
