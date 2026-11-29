package catffee.repositorio;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

public class RespaldoTxt {
    public static void escribir(String nombreArchivo, List<String> lineas) {
        try {
            Path carpeta = Paths.get("cache");
            Files.createDirectories(carpeta);
            Files.write(carpeta.resolve(nombreArchivo), lineas, StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("No se pudo escribir el respaldo " + nombreArchivo + ": " + e.getMessage());
        }
    }
}