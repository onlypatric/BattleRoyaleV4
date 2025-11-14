package dev.patric.battleroyale.persistence;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;

public class BackupService {
    private final File dataFolder;

    public BackupService(File dataFolder) {
        this.dataFolder = dataFolder;
    }

    public void backupArenas(int retention) {
        File arenas = new File(dataFolder, "arenas");
        if (!arenas.isDirectory()) return;
        File backupsRoot = new File(dataFolder, "backups");
        backupsRoot.mkdirs();
        String ts = new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date());
        File dest = new File(backupsRoot, ts);
        dest.mkdirs();
        for (File f : arenas.listFiles((d, n) -> n.endsWith(".yml"))) {
            try {
                Files.copy(f.toPath(), new File(dest, f.getName()).toPath(), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {}
        }
        // prune old backups
        File[] dirs = backupsRoot.listFiles(File::isDirectory);
        if (dirs == null) return;
        Arrays.sort(dirs, Comparator.comparing(File::getName).reversed());
        for (int i = retention; i < dirs.length; i++) deleteRecursive(dirs[i].toPath());
    }

    private void deleteRecursive(Path p) {
        try {
            if (Files.notExists(p)) return;
            Files.walk(p)
                    .sorted(Comparator.reverseOrder())
                    .forEach(path -> { try { Files.deleteIfExists(path); } catch (IOException ignored) {} });
        } catch (IOException ignored) {}
    }
}

