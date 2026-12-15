package shelfwise;

import shelfwise.service.LibraryEngine;
import shelfwise.io.StateManager;
import shelfwise.ui.ConsoleMenu;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Scanner;

public class Main {

    public static void main(String[] args) {

        LibraryEngine engine = new LibraryEngine();

        if (args.length > 1) {
            System.out.println(
                    "Usage: java -cp out shelfwise.Main [save-file]");
            return;
        }

        if (args.length == 1) {

            try {
                new StateManager().load(
                        engine, Path.of(args[0]));

                System.out.println(
                        "[OK] State loaded from " + args[0]);

                engine.logInfo(
                        "Startup state loaded from " + args[0]);

            } catch (IOException | IllegalArgumentException e) {

                System.out.println(
                        "[ERROR] Could not load state: "
                                + e.getMessage());

                engine.logError(
                        "Startup load failed: " + e.getMessage());

                System.out.println(
                        "Starting with default library state.");
            }
        }

        try (Scanner scanner = new Scanner(System.in)) {

            engine.startGenerator();

            ConsoleMenu menu = new ConsoleMenu(engine, scanner);

            menu.run();

        } finally {
            engine.stopGenerator();
        }
    }
}
