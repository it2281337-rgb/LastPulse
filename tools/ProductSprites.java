import javax.imageio.ImageIO;
import java.io.File;
import java.io.IOException;

/** Compile alongside ItemSprites.java. Labels use distinct silhouettes as well as color. */
class ProductSprites extends ItemSprites {
    static void vial(String id, String colors, String... icon) throws IOException {
        palette("abc",colors);
        item(id,"....aaaaaa","....wcbccb","....bbbbba",".....dwwd","....dwcccd",
                "...dwccbbaa","..dwcbbbbbaa","..dwwdddddda",
                "..dw"+icon[0]+"da","..dw"+icon[1]+"da","..dw"+icon[2]+"da",
                "..dwddddddda","..dcbbbbbaaa","...baaaaaaa");
    }
    public static void main(String[] args) throws IOException {
        palette("#dwabc","15233c d1eaf2 fffef9 358c99 65cdbb affbdc");
        item("soap",".........dw",".....w...wd","..wd","..dw...cccc",
             ".....ccwwwwc","...ccwwcccbba",".ccwwccccbbbaa","cwwccccbbbbaaa",
             "wccccbbbbaaaab","cbbbbbaaaaabb","baaaaaaabbb","baaaaabbb",".baabbb","..bb");
        vial("velin","584099 9072eb d1b3ff","aawwaa","waaaaw","wwaaww");
        vial("septara","116554 27bf89 84fdd1","wwaaww","waaaaw","wwaaww");
        vial("venex","336528 86bf2d e3fb5a","waaaaw","wawwaw","waaaaw");
        vial("coagel","832443 e94962 ff9693","wwaaww","waaaaw","aaaaaa");
        vial("impuls","aa4e21 ff9a25 ffe889","wwaaaw","waaaww","aaawww");
        vial("somnil","284b9b 4a9cf5 93ecff","waawww","waawww","waaaaw");
        vial("revita","902757 e65ba6 ffc4e4","aawwaa","aaaaaa","waaaaw");
        ImageIO.write(SHEET.getSubimage(0,0,864,432),"png",new File("build/products.png"));
    }
}
