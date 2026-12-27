package com.vinicin9.afterbeto;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Estado da edição de um projeto, em filesDir/projects/<id>.edit */
final class ProjectSession {
    private static File file(Context c, String id) {
        File dir = new File(c.getFilesDir(), "projects");
        dir.mkdirs();
        return new File(dir, id + ".edit");
    }

    /** Devolve null se o projeto ainda não tem edição salva. */
    static JSONObject load(Context c, String id) throws Exception {
        File f = file(c, id);
        if (!f.exists()) return null;
        byte[] data = new byte[(int) f.length()];
        try (FileInputStream in = new FileInputStream(f)) {
            int read = 0;
            while (read < data.length) {
                int n = in.read(data, read, data.length - read);
                if (n < 0) break;
                read += n;
            }
        }
        return new JSONObject(new String(data, StandardCharsets.UTF_8));
    }

    /** Grava em um temporário e só depois troca, para não corromper o projeto. */
    static void save(Context c, String id, JSONObject data) throws IOException {
        File target = file(c, id);
        File temp = new File(target.getPath() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(temp)) {
            out.write(data.toString().getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        }
        if (!temp.renameTo(target)) throw new IOException("não foi possível salvar");
    }

    static JSONArray array(float[] values) throws Exception {
        JSONArray a = new JSONArray();
        for (float v : values) a.put((double) v);
        return a;
    }
}
