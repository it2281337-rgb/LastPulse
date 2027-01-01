import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import javax.imageio.ImageIO;

/** Run java tools/ItemSprites.java from the project root. Every character is one inventory pixel. */
class ItemSprites {
    static final Path ASSETS = Path.of("src/main/resources/assets/lastpulse");
    static final HashMap<Character, Integer> INK = new HashMap<>();
    static final BufferedImage SHEET = new BufferedImage(4 * 18 * 12, 3 * 18 * 12, BufferedImage.TYPE_INT_RGB);
    static int index;

    static void palette(String keys, String hex) {
        String[] shades = hex.split(" ");
        for (int i = 0; i < keys.length(); i++) INK.put(keys.charAt(i), 0xff000000 | Integer.parseInt(shades[i], 16));
    }

    static void item(String id, String... rows) throws IOException {
        var image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                char pixel = rows[y].charAt(x);
                if (pixel == '.') continue;
                if (x >= 14 || y >= 14 || !INK.containsKey(pixel)) throw new IllegalArgumentException(id + " " + x + "," + y);
                image.setRGB(x+1, y+1, INK.get(pixel));
            }
        }
        // A one-pixel silhouette keeps bright items distinct against pale inventory slots.
        int edge = INK.get('#');
        for (int y = 1; y < 15; y++) for (int x = 1; x < 15; x++) {
            int c = image.getRGB(x,y);
            if (c == 0 || c == edge) continue;
            for (int d : new int[]{-1, 1}) {
                if (image.getRGB(x+d,y) == 0) image.setRGB(x+d,y,edge);
                if (image.getRGB(x,y+d) == 0) image.setRGB(x,y+d,edge);
            }
        }
        ImageIO.write(image, "png", ASSETS.resolve("textures/item/"+id+".png").toFile());
        Files.writeString(ASSETS.resolve("models/item/"+id+".json"), """
                {
                  "parent": "minecraft:item/generated",
                  "textures": {
                    "layer0": "lastpulse:item/%s"
                  }
                }
                """.formatted(id));
        for (int y = 0; y < 216; y++) for (int x = 0; x < 216; x++) {
            int c = (x < 12 || y < 12 || x >= 204 || y >= 204) ? 0 : image.getRGB(x/12-1, y/12-1);
            SHEET.setRGB(index%4*216+x, index/4*216+y, c != 0 ? c : 0xb9c0c4);
        }
        index++;
    }

    public static void main(String[] args) throws IOException {
        Files.createDirectories(ASSETS.resolve("textures/item"));
        Files.createDirectories(ASSETS.resolve("models/item"));
        palette("#abcdw", "202135 3c4259 65728b 97acc0 cfdde4 fffef3");
        palette("efghij", "58333a 895248 b47850 d8a465 f3ce8a fff1c0");
        palette("klmno", "19455b 187584 24abb1 60ded5 c7fff0");
        palette("pqrst", "641f3c a63044 df4043 ff7253 ffaa79");
        palette("uvxyz", "263f76 2866ac 399edd 78dafa d8ffff");

        item("cloth",
            "..............",
            "......jjii....",
            "....jjiiihhi..",
            "..jjiiihhiihh.",
            ".jiiihhiiihhg.",
            "iihhiiiihggff.",
            ".hiiiihggffhi.",
            "..ihggffhiihhg",
            ".ggffhiihhhgg.",
            "..fhhhihggff..",
            "...hghggffh...",
            "....ggff......",
            ".....f........");
        item("makeshift_bandage",
            "..............",
            "....jjii......",
            "..jjihhhg.....",
            ".jihgffhig....",
            "jigf.eeghij...",
            "ihg.eefghhij..",
            "ihgfefgghihh..",
            ".ihggghhiihf..",
            "..hhhhiiigfg..",
            "...giiigfghhi.",
            "....hgffghiihg",
            ".....ff..hi.g.",
            ".........g....");
        item("bandage",
            "..............",
            ".....wwwww....",
            "...wwdddddww..",
            "..wdccbbbccdw.",
            ".wdcb...aabcd.",
            ".wdb.abbcaabd.",
            ".wdcbaaabbccd.",
            ".dwwdcccccddc.",
            ".nddwwwwwwwdc.",
            ".mmnndddddccb.",
            ".ddmmnnnnnmml.",
            "..cddmmmmmll..",
            "....bccccb....");
        item("sterile_bandage",
            "...onononono..",
            "..nmmmmmmmml..",
            "..lowwwwwwdl..",
            "..lozzzzzzdl..",
            "..lowwmmwwdl..",
            "..lowwmmwwdl..",
            "..lommmmmmcl..",
            "..lommmmmmcl..",
            "..lowwmmwwcl..",
            "..lowwmmwwcl..",
            "..lzzzzzzdcl..",
            "..mnnnnnnnml..",
            "..klmlmlmlmk..");
        item("gauze",
            "..............",
            ".....wwwwwwww.",
            "....wdwdwdwdc.",
            "...wwwwwwwwwc.",
            "..wdwdwdwdwcb.",
            ".wwwwwwwwwdcb.",
            "wdwdwdwdwdcbc.",
            "wwwwwwwwwcbcd.",
            "dcdcdcdcdccdb.",
            "bcbcbcbcbcdb..",
            "dcdcdcdcddb...",
            "bcbcbcbcbb....");
        item("plaster",
            "..........iih.",
            ".........jiiih",
            "........jigiih",
            ".......jiigiig",
            "......jdhhiig.",
            ".....jdwwdhg..",
            "....jdwwwwg...",
            "...jihdwwg....",
            "..jiihhdg.....",
            ".jigiihg......",
            "jiigihg.......",
            "iiihhg........",
            ".hhgg.........");
        item("tourniquet",
            "..........dc..",
            ".........dcb..",
            "...aa...dcb...",
            "..cbbaddcb....",
            "..bcbdwcb.aa..",
            "...bdcbaccbaa.",
            "..srbcbbbaaa..",
            ".srrqbaaaa....",
            "srrqqapprr....",
            "rrqqpa.arrq...",
            ".qqpa..arrq...",
            "..pa....aqp...",
            "........aa....");
        item("splint",
            ".........i..h.",
            "........jh.hg.",
            ".......jh.hhg.",
            "......jccchg..",
            ".....jhdwwc...",
            "....jh.hddg...",
            "...jh.hhgc....",
            "..jh.hhg......",
            ".jccchg.......",
            "ihdwwc........",
            "hg.hdd........",
            "g.hhgc........",
            "..hg..........");
        item("antiseptic",
            "....srsrsr....",
            "....rqrqrq....",
            ".....ihhg.....",
            "....jitthg....",
            "...jiihhhgf...",
            "..jitgggfgfe..",
            "..ijdwwrwdce..",
            "..ijdwsrwdce..",
            "..iwdrrrrdce..",
            "..ihdwqqwdce..",
            "..hhdwwwwdce..",
            "..hgggfffgfe..",
            "...gghhhgfe...");
        item("cold_pack",
            "..............",
            ".zyzyzyzyzyzy.",
            ".xvvvvvvvvvvv.",
            ".xyyxxxxxxxyv.",
            "xyyzzxxzxxzxxv",
            "xyyxxzxzxzxxvv",
            "xyxxxxzzzxxxvv",
            "xyxzzzzzzzzzxv",
            "xyxxxxzzzxxxvv",
            "xyxxxzxzxzxxvv",
            ".xyxzxxzxxzxv.",
            ".vxxyyyyyyyvu.",
            ".xvxvxvxvxvxv.");
        item("tweezers",
            "..........wwd.",
            ".........wwddc",
            "........wwcabc",
            ".......wdc..bc",
            "......wdc..bcb",
            ".....wdc...bcb",
            "....wdc...bcb.",
            "...wdc...bcb..",
            "..wdc...bcb...",
            ".wdc...bcb....",
            ".dc...bcb.....",
            ".c...bcb......",
            "....ccb.......",
            "....c.........");
        item("medical_glue",
            "............j.",
            "...........ih.",
            "..........jih.",
            ".........jhg..",
            "........mng...",
            ".......onml...",
            "......wdmlk...",
            ".....jwwdc....",
            "....jhdwwc....",
            "...jhihddb....",
            "..wdhihgb.....",
            ".dwddhgb......",
            "..cddcb.......",
            "...bb.........");
        Files.createDirectories(Path.of("build"));
        ImageIO.write(SHEET, "png", Path.of("build/sprite-preview.png").toFile());
    }
}
