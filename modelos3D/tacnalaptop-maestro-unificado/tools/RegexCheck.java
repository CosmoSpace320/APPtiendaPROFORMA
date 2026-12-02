import java.nio.file.*; import java.util.*; import java.util.regex.*;
/** java RegexCheck.java regex_patrones.tsv  -> compila cada patron con java.util.regex (misma sintaxis que Kotlin Regex en Android) */
public class RegexCheck {
    public static void main(String[] a) throws Exception {
        int ok = 0, bad = 0;
        for (String l : Files.readAllLines(Paths.get(a[0]))) {
            if (l.isEmpty()) continue; int i = l.indexOf('\t'); String ruta = l.substring(0, i), p = l.substring(i + 1);
            try { Pattern.compile(p); ok++; } catch (PatternSyntaxException e) { bad++; System.out.println("FALLA\t" + ruta + "\t" + e.getDescription()); }
        }
        System.out.println("java.util.regex: " + ok + " OK, " + bad + " con error");
    }
}
