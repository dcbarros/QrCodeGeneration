package com.qrcodegeneration;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

/*
 * Padrão de cores utilizado está no formato ARGB hexadecimal onde ele mostra a opacidade nos dois primeiros números:
 * Exemplo: 0xAARRGGBB
 * 
 * AA -> Transparência (https://stackoverflow.com/questions/23201134/transparent-argb-hex-value)
 * RR -> Vermelho
 * GG -> Verde
 * BB -> Azul
 * 
 * Os valores estão em hexadecimal.
 * 
 */

public class Main {
    /**
     * Exemplo de uso. Gera um QR Code com gradiente e logo no centro.
     *
     * @param args ignorado
     * @throws WriterException problemas ao gerar a matriz do QR Code
     * @throws IOException     problemas ao ler/escrever arquivos/imagens
     */
    public static void main(String[] args) throws WriterException, IOException {

        String texto = "https://linktr.ee/devsjava";
        int tamanho = 512;

        Map<EncodeHintType, Object> hints = new HashMap<>();
        hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.H);
        hints.put(EncodeHintType.MARGIN, 1); 
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");

        BitMatrix matrix = new QRCodeWriter().encode(texto, BarcodeFormat.QR_CODE, tamanho, tamanho, hints);

        int startColor = 0xFFFFCD54;
        int endColor   = 0xFF073E26;
        BufferedImage qrImage = renderQrWithGradient(matrix, startColor, endColor, 0x00000000);

        BufferedImage logo = readImageFromResources("/images/logo.png");

        int logoW = qrImage.getWidth() / 5; 
        int logoH = qrImage.getHeight() / 5;
        int posX  = (qrImage.getWidth()  - logoW) / 2;
        int posY  = (qrImage.getHeight() - logoH) / 2;

        Graphics2D g = qrImage.createGraphics();

        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int padding = Math.max(6, logoW / 12);
            Shape bg = new RoundRectangle2D.Double(
                    posX - padding, posY - padding,
                    logoW + padding * 2, logoH + padding * 2,
                    20, 20
            );
            g.setColor(Color.WHITE);
            g.fill(bg);
            g.setStroke(new BasicStroke(2f));
            g.setColor(new Color(0,0,0,30));
            g.draw(bg);

            g.drawImage(logo, posX, posY, logoW, logoH, null);
        } finally {
            g.dispose();
        }

        Path outputDir = Paths.get("target", "qrcodes");
        if (!Files.exists(outputDir)) {
            Files.createDirectories(outputDir);
        }
        Path outputPath = outputDir.resolve("qrcode_gradiente_logo.png");
        ImageIO.write(qrImage, "PNG", outputPath.toFile());

        System.out.println("QRCode com gradiente gerado em: " + outputPath.toAbsolutePath());
    }

    /**
     * Renderiza a imagem do QR Code aplicando um gradiente ARGB sobre os módulos “ligados”
     * (onde {@code matrix.get(x,y)} é {@code true}). Os módulos “desligados” recebem a cor
     * de background (que pode ser transparente).
     *
     * @param matrix         matriz binária do QR Code (ZXing)
     * @param startARGB      cor inicial do gradiente (0xAARRGGBB)
     * @param endARGB        cor final do gradiente (0xAARRGGBB)
     * @param backgroundARGB cor de fundo (0xAARRGGBB). Use {@code 0x00000000} para transparente.
     * @return imagem ARGB do QR renderizado com gradiente
     */
    private static BufferedImage renderQrWithGradient(BitMatrix matrix, int startARGB, int endARGB, int backgroundARGB) {
        int w = matrix.getWidth();
        int h = matrix.getHeight();
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);

        int sa = (startARGB >> 24) & 0xFF, sr = (startARGB >> 16) & 0xFF, sg = (startARGB >> 8) & 0xFF, sb = startARGB & 0xFF;
        int ea = (endARGB >> 24) & 0xFF, er = (endARGB >> 16) & 0xFF, eg = (endARGB >> 8) & 0xFF, eb = endARGB & 0xFF;

        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (matrix.get(x, y)) {
                    double t = ((double) x + (double) y) / (double) (w + h);
                    int a = lerp(sa, ea, t);
                    int r = lerp(sr, er, t);
                    int g  = lerp(sg, eg, t);
                    int b = lerp(sb, eb, t);
                    int argb = ((a & 0xFF) << 24) | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
                    img.setRGB(x, y, argb);
                } else {
                    img.setRGB(x, y, backgroundARGB);
                }
            }
        }
        return img;
    }
    
    /**
     * Interpola linearmente entre dois inteiros de canal (0–255).
     * @param start valor inicial
     * @param end   valor final
     * @param t     fração (0–1), valores fora do intervalo são “clampados”
     * @return valor inteiro interpolado (0–255)
     */
    private static int lerp(int start, int end, double t) {
        return (int) Math.round(start + (end - start) * clamp01(t));
    }
   
    /**
     * Restringe um valor ao intervalo [0, 1].
     * @param v valor qualquer
     * @return 0 se v &lt; 0, 1 se v &gt; 1, v caso contrário
     */
    private static double clamp01(double v) {
        if (v < 0.0) return 0.0;
        if (v > 1.0) return 1.0;
        return v;
    }


    /**
     * Lê uma imagem do classpath (ex.: {@code /images/logo.png}).
     *
     * @param resourcePath caminho no classpath (prefixado com '/')
     * @return imagem carregada
     * @throws IOException se o recurso não for encontrado ou não puder ser lido
     */
    private static BufferedImage readImageFromResources(String resourcePath) throws IOException {
        InputStream is = Main.class.getResourceAsStream(resourcePath);
        if (is == null) {
            throw new FileNotFoundException("Recurso não encontrado no classpath: " + resourcePath);
        }
        try {
            return ImageIO.read(is);
        } finally {
            is.close();
        }
    }
}
