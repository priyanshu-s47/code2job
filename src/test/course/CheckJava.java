import java.io.*;
import java.lang.reflect.InvocationTargetException;
import java.net.*;
import java.nio.file.*;
import javax.tools.*;

/**
 * Helper of check.js. Every folder inside args[0] holds Main.java and the inputs 0.in, 1.in and so on.
 * Writes what the program printed to 0.out, 1.out, then the character 1, then the error. One Java for all
 * programs, because starting Java hundreds of times is slow.
 */
class CheckJava {

    public static void main(String[] args) throws Exception {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        PrintStream screen = System.out;
        for (File folder : new File(args[0]).listFiles(File::isDirectory)) {
            Path dir = folder.toPath();
            var errors = new ByteArrayOutputStream();
            if (compiler.run(null, errors, errors, "-encoding", "UTF-8", "-nowarn", "-proc:none", "-d", dir.toString(), dir.resolve("Main.java").toString()) != 0) {
                Files.write(dir.resolve("error.txt"), errors.toByteArray());
                continue;
            }
            for (int i = 0; Files.exists(dir.resolve(i + ".in")); i++) {
                var printed = new ByteArrayOutputStream();
                String[] error = {"too long"};
                System.setOut(new PrintStream(printed, true, "UTF-8"));
                System.setIn(new ByteArrayInputStream(Files.readAllBytes(dir.resolve(i + ".in"))));
                Thread thread = new Thread(null, () -> error[0] = run(dir), "test", 1 << 24);
                thread.setDaemon(true);
                thread.start();
                thread.join(5000);
                System.setOut(screen);
                Files.writeString(dir.resolve(i + ".out"), printed.toString("UTF-8") + "\u0001" + error[0]);
            }
        }
        System.exit(0);
    }

    private static String run(Path dir) {
        try (var loader = new URLClassLoader(new URL[]{dir.toUri().toURL()}, null)) {
            var main = loader.loadClass("Main").getDeclaredMethod("main", String[].class);
            main.setAccessible(true);
            main.invoke(null, (Object) new String[0]);
            return "";
        } catch (InvocationTargetException e) {
            return String.valueOf(e.getCause());
        } catch (Throwable e) {
            return e.toString();
        }
    }
}
