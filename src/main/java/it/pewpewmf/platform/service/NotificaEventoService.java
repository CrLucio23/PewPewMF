package it.pewpewmf.platform.service;

import it.pewpewmf.platform.model.NotificaEvento;
import it.pewpewmf.platform.repository.NotificaEventoRepository;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.net.ssl.*;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@EnableScheduling
public class NotificaEventoService {
    private final NotificaEventoRepository notifiche;
    private final Environment env;
    public NotificaEventoService(NotificaEventoRepository notifiche, Environment env) {
        this.notifiche = notifiche; this.env = env;
    }
    @Transactional
    public void accoda(String email, String testo) {
        var n = new NotificaEvento(); n.setDestinatario(email); n.setTesto(testo); notifiche.save(n);
    }
    @Scheduled(fixedDelay = 60000)
    public void inviaPendenti() {
        String host = env.getProperty("pewpew.smtp.host", "");
        if (host.isBlank()) return;
        for (var n : notifiche.findTop20ByInviataFalseOrderByIdAsc()) {
            try {
                invia(host, n); n.setInviata(true); notifiche.save(n);
            } catch (IOException | IllegalArgumentException ex) {
                org.slf4j.LoggerFactory.getLogger(getClass()).warn("Invio notifica evento {} non riuscito; nuovo tentativo programmato.", n.getId());
            }
        }
    }
    private void invia(String host, NotificaEvento n) throws IOException {
        int port = env.getProperty("pewpew.smtp.port", Integer.class, 587);
        String from = env.getRequiredProperty("pewpew.smtp.from");
        if (!from.matches("[^\\s<>@]+@[^\\s<>@]+") || !n.getDestinatario().matches("[^\\s<>@]+@[^\\s<>@]+"))
            throw new IOException("Indirizzo email non valido");
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), 10000); socket.setSoTimeout(10000);
            var in = reader(socket); var out = writer(socket);
            risposta(in, 220); comando(out, in, "EHLO pewpewmf.local", 250);
            comando(out, in, "STARTTLS", 220);
            try (SSLSocket tls = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault()).createSocket(socket, host, port, true)) {
                var params = tls.getSSLParameters(); params.setEndpointIdentificationAlgorithm("HTTPS"); tls.setSSLParameters(params);
                tls.setSoTimeout(10000); tls.startHandshake(); in = reader(tls); out = writer(tls);
                comando(out, in, "EHLO pewpewmf.local", 250);
                String user = env.getProperty("pewpew.smtp.username", "");
                if (!user.isBlank()) {
                    comando(out, in, "AUTH LOGIN", 334);
                    comando(out, in, codifica(user), 334);
                    comando(out, in, codifica(env.getRequiredProperty("pewpew.smtp.password")), 235);
                }
                comando(out, in, "MAIL FROM:<" + from + ">", 250);
                comando(out, in, "RCPT TO:<" + n.getDestinatario() + ">", 250);
                comando(out, in, "DATA", 354);
                out.write("From: " + from + "\r\nTo: " + n.getDestinatario()
                        + "\r\nSubject: Aggiornamento evento PEWPEW MF\r\nMIME-Version: 1.0\r\nContent-Type: text/plain; charset=UTF-8\r\nContent-Transfer-Encoding: base64\r\n\r\n"
                        + Base64.getMimeEncoder().encodeToString(n.getTesto().getBytes(StandardCharsets.UTF_8)) + "\r\n.\r\n");
                out.flush(); risposta(in, 250);
            }
        }
    }
    private String codifica(String s) { return Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8)); }
    private BufferedReader reader(Socket s) throws IOException { return new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.US_ASCII)); }
    private BufferedWriter writer(Socket s) throws IOException { return new BufferedWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.US_ASCII)); }
    private void comando(BufferedWriter out, BufferedReader in, String testo, int codice) throws IOException {
        out.write(testo + "\r\n"); out.flush(); risposta(in, codice);
    }
    private void risposta(BufferedReader in, int codice) throws IOException {
        String r;
        do { r = in.readLine(); if (r == null || r.length() < 3 || !r.startsWith(String.valueOf(codice))) throw new IOException("Errore SMTP"); }
        while (r.length() > 3 && r.charAt(3) == '-');
    }
}
