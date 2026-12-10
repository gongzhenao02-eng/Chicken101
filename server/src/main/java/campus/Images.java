package campus;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Base64;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

record Images(String type, byte[] bytes) {
    static Images read(String value) {
        if (value.isEmpty()) return null;
        byte[] original = Base64.getDecoder().decode(value);
        if (original.length > 3 * 1024 * 1024) throw Store.error(413, "图片大小上限 3 MB");
        try (var source = new MemoryCacheImageInputStream(new ByteArrayInputStream(original))) {
            var candidates = ImageIO.getImageReaders(source);
            if (!candidates.hasNext()) throw Store.error(400, "请选择 PNG 或 JPEG 图片");
            var reader = candidates.next();
            try {
                String format = reader.getFormatName().toLowerCase(java.util.Locale.ROOT);
                if (!format.equals("png") && !format.equals("jpeg"))
                    throw Store.error(400, "请选择 PNG 或 JPEG 图片");
                reader.setInput(source, true, true);
                if (reader.getWidth(0) > 4096 || reader.getHeight(0) > 4096)
                    throw Store.error(400, "图片边长上限为 4096 像素");
                var result = new java.io.ByteArrayOutputStream();
                ImageIO.write(reader.read(0), format, result);
                if (result.size() > 6 * 1024 * 1024) throw Store.error(413, "处理后的图片太大，请先缩小后重试");
                return new Images("image/" + format, result.toByteArray());
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw Store.error(400, "图片读取失败");
        }
    }
}
