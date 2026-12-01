import java.util.function.BiConsumer;

/** Planting bands aligned to the game coordinates using the campus map and site photos. */
final class CampusLandscaping {
    private CampusLandscaping() { }

    static void placeTrees(BiConsumer<Double, Double> plant) {
        // Extra avenues in the second survey. Existing clearances still filter each trunk.
        row(plant, 1009,846,1174,843,11);
        row(plant, 1375,679,1486,680,7);
        row(plant, 1545,680,1650,678,6);
        row(plant, 287,993,294,946,5);
        row(plant, 269,934,253,878,6);
        row(plant, 1297,202,1443,182,9);
        row(plant, 1483,178,1674,179,12);
        row(plant, 440,1004,569,1003,7);
        row(plant, 285, 383, 795, 383, 24);
        row(plant, 300, 353, 790, 353, 22);
        row(plant, 824, 284, 982, 235, 10);
        row(plant, 184, 677, 295, 649, 8);
        row(plant, 188, 701, 296, 680, 7);
        row(plant, 441, 431, 440, 489, 5);
        row(plant, 476, 428, 475, 488, 5);
        row(plant, 649, 685, 649, 767, 5);
        row(plant, 530, 881, 416, 882, 6);
        // Academic Avenue: narrow planting beds against CCTW and the Library, with open lawn between.
        row(plant, 1020, 673, 1170, 673, 9);
        row(plant, 1010, 721, 1155, 721, 9);
        // Academic Quad: the lines of trees are on the east and west edges of the broad lawns.
        row(plant, 850, 582, 850, 835, 12);
        row(plant, 969, 584, 968, 842, 12);
        // South entrance: wooded edges, with gaps at the gates and an open square at the tower.
        row(plant, 427, 1062, 967, 1051, 28);
        row(plant, 1055, 1044, 1179, 1044, 8);
        row(plant, 1265, 1047, 1387, 1047, 8);
        row(plant, 1475, 1050, 1667, 1050, 12);
        // The western walk frames the open civic lawn. Leave the cross street and door forecourts open.
        row(plant,1202,904,1203,946,3);
        row(plant,1204,813,1204,847,3);
        row(plant,1204,742,1203,757,2);
        // Phase I aerial coverage shows planting along the perimeter and the north shore.
        row(plant, 234, 740, 298, 1021, 15);
        row(plant, 332, 1091, 403, 1073, 6);
        row(plant, 379, 521, 455, 521, 5);
        row(plant, 490, 520, 585, 520, 6);
    }

    private static void row(BiConsumer<Double, Double> plant, double x1, double y1,
                            double x2, double y2, int count) {
        for (int index = 0; index < count; index++) {
            double fraction = (double) index / (count - 1);
            plant.accept(x1 + (x2 - x1) * fraction, y1 + (y2 - y1) * fraction);
        }
    }
}
