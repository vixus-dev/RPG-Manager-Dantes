package br.com.dantesrpg.model.map.persistence;

import br.com.dantesrpg.model.map.EstadoMapa;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import javax.imageio.ImageIO;

/** O PNG identifica o mapa no seletor. Para salas, o JSON é o estado integral e autoritativo. */
public final class ArquivoMapa {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private ArquivoMapa() {}

    public static Path json(Path imagem) {
        String nome = imagem.getFileName().toString();
        return imagem.resolveSibling(nome.substring(0, nome.lastIndexOf('.')) + ".json");
    }

    public static MapMetadata ler(InputStream fluxo) throws IOException {
        if (fluxo == null) return null;
        try (var leitor = new InputStreamReader(fluxo, StandardCharsets.UTF_8)) {
            return GSON.fromJson(leitor, MapMetadata.class);
        }
    }

    public static MapMetadata ler(Path imagem) throws IOException {
        Path arquivo = json(imagem);
        return Files.exists(arquivo) ? ler(Files.newInputStream(arquivo)) : null;
    }

    public static void salvar(Path imagem, EstadoMapa estado, MapMetadata meta) throws IOException {
        var destino = imagem.toAbsolutePath();
        var pasta = destino.getParent();
        var dados = Files.createTempFile(pasta, "mapa-", ".json.tmp");
        try {
            try (var writer = Files.newBufferedWriter(dados, StandardCharsets.UTF_8)) {
                GSON.toJson(meta, writer);
            }
            if (meta.salas != null) {
                BufferedImage png = new BufferedImage(estado.getLargura(), estado.getAltura(), BufferedImage.TYPE_INT_RGB);
                for (int x = 0; x < png.getWidth(); x++) for (int y = 0; y < png.getHeight(); y++)
                    png.setRGB(x,y,estado.getTile(x,y).getRgbKey());
                var temp = Files.createTempFile(pasta, "mapa-", ".png.tmp");
                try {
                    if (!ImageIO.write(png, "png", temp.toFile())) throw new IOException("Codificador PNG indisponível");
                    substituir(temp, destino);
                } finally {
                    Files.deleteIfExists(temp);
                }
            }
            substituir(dados, json(destino));
        } finally {
            Files.deleteIfExists(dados);
        }
    }

    private static void substituir(Path tmp, Path alvo) throws IOException {
        try {
            Files.move(tmp, alvo, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp, alvo, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
