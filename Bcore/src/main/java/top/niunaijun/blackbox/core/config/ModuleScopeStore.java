package top.niunaijun.blackbox.core.config;

import android.util.AtomicFile;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/** Server-owned private state; never rewrites the existing Xposed parcel config. */
public final class ModuleScopeStore {
    private final AtomicFile file;

    public ModuleScopeStore(File path) {
        file = new AtomicFile(path);
    }

    private Properties read() throws IOException {
        Properties result = new Properties();
        if (file.getBaseFile().exists() || new File(file.getBaseFile() + ".bak").exists()) {
            try (FileInputStream input = file.openRead()) { result.load(input); }
        }
        return result;
    }

    public synchronized List<String> get(String module) throws IOException {
        return ModuleScopeRules.decode(read().getProperty(module));
    }

    public synchronized Map<String, List<String>> readAll() throws IOException {
        Map<String, List<String>> result = new HashMap<>();
        Properties properties = read();
        for (String name : properties.stringPropertyNames()) {
            result.put(name, ModuleScopeRules.decode(properties.getProperty(name)));
        }
        return result;
    }

    public synchronized void set(String module, List<String> scope) throws IOException {
        ModuleScopeRules.target(0, module); // Validate the module key as well as selected targets.
        Properties properties = read();
        if (scope == null) properties.remove(module);
        else properties.setProperty(module, ModuleScopeRules.encode(scope));
        File parent = file.getBaseFile().getParentFile();
        if (parent == null || (!parent.isDirectory() && !parent.mkdirs())) throw new IOException("Cannot create scope directory");
        FileOutputStream output = file.startWrite();
        try {
            properties.store(output, "BlackBox module scopes: virtual-user:package");
            file.finishWrite(output);
        } catch (IOException | RuntimeException error) {
            file.failWrite(output);
            throw error;
        }
    }
}
