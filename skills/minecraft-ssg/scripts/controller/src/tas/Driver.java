package tas;

import static tas.T.*;

/** Client tick dispatcher for the fixed-seed route. The End is dispatched in T.run. */
public final class Driver {
    private enum Stage { FRONT, FORT, ROAD, DOOR }
    private static Stage stage;

    private static void enter(Stage next) {
        stage=next;
        RCraft.reset();
        RPath.newWorld();
        log("Stage "+switch(next) {
            case FRONT -> "Front";
            case FORT -> "Fort";
            case ROAD -> "Road";
            case DOOR -> "Door";
        });
    }

    public static void run() {
        if (tick==1) {
            Front.reset();
            Fort.reset();
            Road.reset();
            Door.reset();
            enter(Stage.FRONT);
        }
        if (scene==1 && stage==Stage.FRONT) {
            // Preserve the original seven-tick entry cadence at the first portal.
            if (!PclRun.realtime && (tick-1)%7!=0) return;
            enter(Stage.FORT);
        }
        if (scene==2 && stage!=Stage.DOOR) enter(Stage.DOOR);
        switch(stage) {
            case FRONT -> Front.run();
            case FORT -> {
                if (Fort.run()) {
                    log("Stage done Fort "+bag());
                    enter(Stage.ROAD);
                }
            }
            case ROAD -> {
                if (Road.run()) {
                    log("Stage done Road "+bag());
                    enter(Stage.DOOR);
                }
            }
            case DOOR -> Door.run();
        }
    }
}
