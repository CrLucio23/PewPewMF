package it.pewpewmf.platform.service;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Service
public class FotoProdottoService {
    private final Path directory;

    public FotoProdottoService(@Value("${app.foto-prodotti.directory:uploads/prodotti}") String directory) {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
    }

    public String getResourceLocation() {
        String uri = directory.toUri().toString();
        return uri.endsWith("/") ? uri : uri + "/";
    }

    public String salva(MultipartFile foto) {
        if (foto == null || foto.isEmpty()) {
            throw new BusinessException("Seleziona una foto del prodotto.");
        }
        if (foto.getSize() > 5 * 1024 * 1024) {
            throw new BusinessException("La foto deve essere al massimo di 5 MB.");
        }
        Path destinazione = null;
        try (var stream = foto.getInputStream();
             ImageInputStream input = ImageIO.createImageInputStream(stream)) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new BusinessException("Carica una foto JPEG o PNG valida.");
            ImageReader reader = readers.next();
            BufferedImage immagine;
            try {
                String formato = reader.getFormatName();
                if (!formato.equalsIgnoreCase("JPEG") && !formato.equalsIgnoreCase("PNG")) {
                    throw new BusinessException("Sono consentite solo foto JPEG e PNG.");
                }
                reader.setInput(input);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > 16000000) {
                    throw new BusinessException("La foto deve contenere al massimo 16 megapixel.");
                }
                immagine = reader.read(0);
            } finally {
                reader.dispose();
            }
            Files.createDirectories(directory);
            destinazione = directory.resolve(UUID.randomUUID() + ".png");
            if (!ImageIO.write(immagine, "png", destinazione.toFile())) {
                throw new IOException("Codifica immagine non disponibile");
            }
            Path salvata = destinazione;
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) elimina(salvata);
                }
            });
            return "/uploads/prodotti/" + destinazione.getFileName();
        } catch (IOException ex) {
            if (destinazione != null) elimina(destinazione);
            throw new BusinessException("Impossibile salvare la foto. Riprova con un file JPEG o PNG valido.");
        }
    }

    private void elimina(Path foto) {
        try {
            Files.deleteIfExists(foto);
        } catch (IOException ex) {
            org.slf4j.LoggerFactory.getLogger(getClass()).warn("Impossibile rimuovere la foto non salvata", ex);
        }
    }
}
