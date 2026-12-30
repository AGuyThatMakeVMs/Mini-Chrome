package com.thedarkone.minichrome;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.security.KeyStore;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * v2.2: gerenciador de senhas próprio. Guarda site/usuário/senha criptografados com AES-GCM:
 * a chave fica no Android Keystore (alias mc_pass_key). Se o aparelho/ambiente não tiver
 * Keystore (ex.: testes na JVM), usa uma chave AES aleatória guardada ofuscada nas preferências.
 */
public final class PasswordStore {
    private static final String PREFS = "mc_passwords";
    private static final String K_ENTRIES = "entries";
    private static final String K_SOFT_KEY = "soft_key";
    private static final String ALIAS = "mc_pass_key";
    private static final int MAX_ENTRIES = 80;

    public static final class Entry {
        public String site;
        public String user;
        public String pass;
        public long time;
        public Entry() {}
        public Entry(String site, String user, String pass, long time) {
            this.site = site; this.user = user; this.pass = pass; this.time = time;
        }
    }

    private static PasswordStore inst;
    private final Context app;
    private final SharedPreferences sp;
    // v2.3: cache em memória (evita descriptografar AES-GCM a cada consulta na thread principal)
    private String cachedRaw;
    private List<Entry> cachedList;
    private SecretKey cachedKey;
    private boolean keyResolved;

    private PasswordStore(Context c) {
        app = c.getApplicationContext();
        sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static synchronized PasswordStore get(Context c) {
        Context a = c.getApplicationContext();
        if (inst == null || inst.app != a) inst = new PasswordStore(c);
        return inst;
    }

    public static synchronized void reload() { inst = null; }

    // ---------------- criptografia ----------------

    private SecretKey softKey() {
        try {
            String stored = sp.getString(K_SOFT_KEY, null);
            byte[] raw = stored != null ? xor(Base64.decode(stored, Base64.NO_WRAP)) : null;
            if (raw == null || raw.length != 32) {
                raw = new byte[32];
                new SecureRandom().nextBytes(raw);
                sp.edit().putString(K_SOFT_KEY, Base64.encodeToString(xor(raw), Base64.NO_WRAP)).apply();
            }
            return new SecretKeySpec(raw, "AES");
        } catch (Throwable t) {
            return null;
        }
    }

    private static byte[] xor(byte[] b) {
        if (b == null) return null;
        byte[] o = new byte[b.length];
        for (int i = 0; i < b.length; i++) o[i] = (byte) (b[i] ^ 0x5A);
        return o;
    }

    private SecretKey key() {
        if (keyResolved && cachedKey != null) return cachedKey;
        SecretKey k = resolveKey();
        if (k != null) { cachedKey = k; keyResolved = true; }
        return k;
    }

    private SecretKey resolveKey() {
        try {
            KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
            ks.load(null);
            if (ks.containsAlias(ALIAS)) {
                java.security.Key k = ks.getKey(ALIAS, null);
                if (k instanceof SecretKey) return (SecretKey) k;
            }
            KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            kg.init(new KeyGenParameterSpec.Builder(ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build());
            return kg.generateKey();
        } catch (Throwable t) {
            return softKey();
        }
    }

    /** Criptografa com AES-GCM. Devolve "1:<iv b64>:<texto b64>" ou null. */
    String encrypt(String plain) {
        if (plain == null) return null;
        try {
            SecretKey k = key();
            if (k == null) return null;
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, k);
            byte[] iv = c.getIV();
            byte[] ct = c.doFinal(plain.getBytes("UTF-8"));
            return "1:" + Base64.encodeToString(iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(ct, Base64.NO_WRAP);
        } catch (Throwable t) {
            return null;
        }
    }

    /** Descriptografa o valor de encrypt(). Devolve null se falhar. */
    String decrypt(String stored) {
        if (stored == null) return null;
        try {
            String[] p = stored.split(":");
            if (p.length != 3) return null;
            byte[] iv = Base64.decode(p[1], Base64.NO_WRAP);
            byte[] ct = Base64.decode(p[2], Base64.NO_WRAP);
            SecretKey k = key();
            if (k == null) return null;
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, k, new GCMParameterSpec(128, iv));
            return new String(c.doFinal(ct), "UTF-8");
        } catch (Throwable t) {
            return null;
        }
    }

    // ---------------- armazenamento ----------------

    private static String toJson(List<Entry> list) {
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (Entry e : list) {
            if (e == null) continue;
            if (!first) sb.append(',');
            first = false;
            sb.append('{')
              .append("\"site\":").append(MiniJson.quote(e.site == null ? "" : e.site)).append(',')
              .append("\"user\":").append(MiniJson.quote(e.user == null ? "" : e.user)).append(',')
              .append("\"pass\":").append(MiniJson.quote(e.pass == null ? "" : e.pass)).append(',')
              .append("\"time\":").append(e.time)
              .append('}');
        }
        return sb.append(']').toString();
    }

    private static List<Entry> fromJson(String json) {
        List<Entry> out = new ArrayList<>();
        for (String obj : MiniJson.splitObjectArray(json)) {
            java.util.Map<String, String> m = MiniJson.parseFlatObject(obj);
            if (m.isEmpty()) continue;
            Entry e = new Entry();
            e.site = m.get("site") == null ? "" : m.get("site");
            e.user = m.get("user") == null ? "" : m.get("user");
            e.pass = m.get("pass") == null ? "" : m.get("pass");
            e.time = MiniJson.toLong(m.get("time"), 0);
            if (!e.site.isEmpty() && e.pass != null && !e.pass.isEmpty()) out.add(e);
        }
        return out;
    }

    /** Lista de senhas salvas (mais recentes primeiro). */
    public List<Entry> list() {
        try {
            String stored = sp.getString(K_ENTRIES, null);
            if (stored == null) return new ArrayList<>();
            if (cachedList != null && stored.equals(cachedRaw)) return new ArrayList<>(cachedList);
            String json = decrypt(stored);
            if (json == null) return new ArrayList<>();
            List<Entry> parsed = fromJson(json);
            cachedRaw = stored;
            cachedList = parsed;
            return new ArrayList<>(parsed);
        } catch (Throwable t) {
            return new ArrayList<>();
        }
    }

    private void write(List<Entry> list) {
        try {
            String json = toJson(list);
            String enc = encrypt(json);
            if (enc != null) {
                sp.edit().putString(K_ENTRIES, enc).apply();
                cachedRaw = enc;
                cachedList = new ArrayList<>(list);
            }
        } catch (Throwable ignored) {}
    }

    /** Acha a senha salva para um host (ignora "www." e diferença de maiúsculas). */
    public Entry find(String host) {
        String key = LoginScripts.siteKey(host);
        if (key.isEmpty()) return null;
        for (Entry e : list()) {
            if (key.equals(LoginScripts.siteKey(e.site))) return e;
        }
        return null;
    }

    /** Salva (ou atualiza) a senha de site+usuário. */
    public void save(String site, String user, String pass) {
        if (site == null || site.trim().isEmpty() || pass == null || pass.isEmpty()) return;
        String s = LoginScripts.siteKey(site);
        String u = user == null ? "" : user.trim();
        List<Entry> list = list();
        List<Entry> out = new ArrayList<>();
        out.add(new Entry(s, u, pass, System.currentTimeMillis()));
        for (Entry e : list) {
            if (LoginScripts.siteKey(e.site).equals(s) && (e.user == null ? "" : e.user).equals(u)) continue;
            out.add(e);
            if (out.size() >= MAX_ENTRIES) break;
        }
        write(out);
    }

    /** Remove a senha de site+usuário. */
    public void remove(String site, String user) {
        String s = LoginScripts.siteKey(site);
        String u = user == null ? "" : user.trim();
        List<Entry> out = new ArrayList<>();
        for (Entry e : list()) {
            if (LoginScripts.siteKey(e.site).equals(s) && (e.user == null ? "" : e.user).equals(u)) continue;
            out.add(e);
        }
        write(out);
    }

    public void clear() {
        sp.edit().remove(K_ENTRIES).apply();
        cachedRaw = null;
        cachedList = null;
    }
}
