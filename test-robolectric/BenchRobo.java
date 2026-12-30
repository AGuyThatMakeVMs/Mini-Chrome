import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import com.thedarkone.minichrome.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Benchmark Robolectric (v2.3): compara caminhos antigos (recomputando tudo) com os novos (cache/parcial). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, manifest = Config.NONE)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class BenchRobo {
    static long best(Runnable r, int warm, int iters) {
        for (int i = 0; i < warm; i++) r.run();
        long b = Long.MAX_VALUE;
        for (int round = 0; round < 3; round++) {
            long t0 = System.nanoTime();
            for (int i = 0; i < iters; i++) r.run();
            long dt = System.nanoTime() - t0;
            if (dt < b) b = dt;
        }
        return b;
    }
    static void show(String name, long ns, int iters) {
        System.out.println(String.format(Locale.US, "%-44s %8.3f ms total  %9.1f us/op  (%d op)", name, ns / 1e6, ns / 1000.0 / iters, iters));
    }
    static int countViews(View v) {
        int n = 1;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) n += countViews(g.getChildAt(i));
        }
        return n;
    }

    @Test public void bench() throws Exception {
        final Context app = RuntimeEnvironment.getApplication();
        L.set("pt");
        Settings.reload();
        final Settings st = Settings.get(app);
        st.clearSearchHistory();
        st.clearDownloads();
        for (int i = 0; i < 30; i++) st.addSearchHistory("pesquisa anterior " + i + " mini chrome");
        final SharedPreferences sp = app.getSharedPreferences("mini_chrome", Context.MODE_PRIVATE);
        final String histRaw = sp.getString("search_history", "");
        show("searchHistory(30) ANTES (reparse por chamada)", best(() -> MiniJson.parseStringArray(sp.getString("search_history", "")), 200, 2000), 2000);
        show("searchHistory(30) DEPOIS (cache em memoria)", best(() -> st.searchHistory(), 200, 2000), 2000);

        List<Downloads.Entry> list = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            Downloads.Entry e = new Downloads.Entry(1000 + i, "arquivo_foto_video_" + i + ".jpg",
                    "https://exemplo.com/arquivos/download/" + i + "/arquivo_foto_video_" + i + ".jpg?token=abc" + i,
                    "image/jpeg", 1767000000000L + i * 1000L);
            e.total = 5_000_000 + i; e.done = (i % 3 == 0) ? e.total : 1_200_000; e.status = (i % 3 == 0) ? 1 : 0;
            list.add(e);
        }
        st.saveDownloads(list);
        show("downloads(30) ANTES (fromJson por chamada)", best(() -> Downloads.fromJson(sp.getString("downloads", "")), 100, 1000), 1000);
        show("downloads(30) DEPOIS (cache em memoria)", best(() -> st.downloads(), 100, 1000), 1000);

        // PasswordStore: ANTES = instancia nova a cada consulta (descriptografa tudo); DEPOIS = cache
        PasswordStore.reload();
        PasswordStore ps = PasswordStore.get(app);
        ps.clear();
        for (int i = 0; i < 10; i++) ps.save("site" + i + ".com", "user" + i + "@exemplo.com", "segredo" + i);
        show("PasswordStore.list(10) ANTES (sem cache)", best(() -> { PasswordStore.reload(); PasswordStore.get(app).list(); }, 3, 30), 30);
        PasswordStore.reload();
        final PasswordStore ps2 = PasswordStore.get(app);
        ps2.list(); // aquece o cache
        show("PasswordStore.list(10) DEPOIS (cache)", best(() -> ps2.list(), 10, 300), 300);

        // Painel de transferências: rebuild completo vs atualização parcial
        Settings.reload();
        final Settings st2 = Settings.get(app);
        st2.clearDownloads();
        final List<Downloads.Entry> dl = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            Downloads.Entry e = new Downloads.Entry(2000 + i, "arquivo_" + i + ".jpg", "https://exemplo.com/a" + i, "image/jpeg", 1700000000000L + i);
            e.total = 1_000_000; e.done = 500_000; e.status = i == 0 ? Downloads.STATUS_RUNNING : Downloads.STATUS_DONE;
            dl.add(e);
        }
        st2.saveDownloads(dl);
        final BrowserWindow w = new BrowserWindow(app, new BrowserWindow.Callbacks() {
            public void onDrag(int dx, int dy) {}
            public void onDragEnd() {}
            public void onResizeEdge(int edge, int dx, int dy) {}
            public void onResizeEnd() {}
            public void onMinimize() {}
            public void onMaximizeToggle() {}
            public void onCloseRequested() {}
            public void onTabsChanged() {}
            public void onToast(String m) {}
            public void onExternalUrl(String u) {}
            public void onAddressFocused() {}
        });
        w.setTransfersOpen(true);
        final int[] viewsBefore = {0};
        final int[] viewsAfter = {0};
        final long[] rebuildNs = {Long.MAX_VALUE};
        final long[] updateNs = {Long.MAX_VALUE};
        final int iters = 40;
        java.lang.reflect.Field fl = BrowserWindow.class.getDeclaredField("transfersList");
        fl.setAccessible(true);
        final View transfersList = (View) fl.get(w);
        for (int round = 0; round < 4; round++) {
            // rebuild completo (ANTES)
            long t0 = System.nanoTime();
            for (int i = 0; i < iters; i++) {
                dl.get(0).done = 100_000 + i * 1000;
                st2.saveDownloads(dl);
                w.rebuildTransfersPanel();
            }
            long dt = System.nanoTime() - t0;
            viewsBefore[0] = countViews(transfersList);
            if (dt < rebuildNs[0]) rebuildNs[0] = dt;
            // atualização parcial (DEPOIS)
            t0 = System.nanoTime();
            for (int i = 0; i < iters; i++) {
                dl.get(0).done = 300_000 + i * 1000;
                st2.saveDownloads(dl);
                w.updateTransfersPanel();
            }
            dt = System.nanoTime() - t0;
            if (dt < updateNs[0]) updateNs[0] = dt;
        }
        viewsAfter[0] = countViews(transfersList);
        show("transfers panel ANTES (rebuild completo)", rebuildNs[0], iters);
        show("transfers panel DEPOIS (1 TextView alterada)", updateNs[0], iters);
        System.out.println("views na lista de transferencias (20 linhas): " + viewsBefore[0] + " (todas recriadas a cada rebuild); na atualizacao parcial: 0 criadas, 1 TextView reescrita (total " + viewsAfter[0] + ")");
        System.out.println("linhas montadas: " + w.transferRowCount() + "  polling ativo: " + w.isTransfersPolling());
        w.setTransfersOpen(false);
        w.destroy();
    }
}
