import com.muahan.hunters.hud.*;
import java.io.*;
import java.util.zip.*;
import javax.imageio.ImageIO;

// java -cp target/classes checks/PackCheck.java
class PackCheck {
    public static void main(String[] args) throws Exception {
        HudPack pack = new HudPack(); pack.generate(75);
        HudPack again = new HudPack(); again.generate(75);
        if (!java.util.Arrays.equals(pack.zipBytes(),again.zipBytes())) throw new AssertionError("unstable archive");
        int hearts = 0, sheets = 0;
        try (var z = new ZipInputStream(new ByteArrayInputStream(pack.zipBytes()))) {
            for (ZipEntry e; (e = z.getNextEntry()) != null;) {
                String name = e.getName();
                if (!name.endsWith(".png")) continue;
                var img = ImageIO.read(new ByteArrayInputStream(z.readAllBytes()));
                if (name.contains("/heart/")) {
                    hearts++;
                    for(int x=0;x<9;x++) for(int y=0;y<9;y++) if ((img.getRGB(x,y)>>>24)!=0) throw new AssertionError(name);
                    continue;
                }
                sheets++;
                if (name.contains("markers")) for (int i=20;i<=52;i++)
                    if ((img.getRGB(i%8*16+3,i/8*16+7)>>>24)==0) throw new AssertionError("terrain " + i);
                int w = name.contains("panel") ? 96 : name.contains("markers") ? 16 : name.contains("big") ? 14 : 7;
                int h = w==7 ? 9 : w==14 ? 18 : w;
                for(int x=0;x<img.getWidth();x+=w) for(int y=0;y<img.getHeight();y+=h)
                    for(int dx:new int[]{0,w-1}) for(int dy:new int[]{0,h-1})
                        if (img.getRGB(x+dx,y+dy) != (3<<24 | w<<16 | h<<8 | 1)) throw new AssertionError(name+" "+x+","+y);
            }
        }
        if (hearts!=44 || sheets!=4) throw new AssertionError();
        System.out.println("PASS: 44 heart textures, 4 HUD sheets");
    }
}
