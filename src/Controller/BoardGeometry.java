package Controller;

import java.awt.Point;
import java.util.ArrayList;
import java.util.List;

/** Shared inner route for the game and its isolated tutorial. */
public final class BoardGeometry {
    private BoardGeometry() { }

    /** Clockwise outer/middle ring, indexed from its top-left corner. */
    public static List<Point> ringPath(int boardSize,int ring) {
        int n=boardSize-2*ring;
        if(ring<0 || n<2) throw new IllegalArgumentException("Invalid board ring");
        List<Point> path=new ArrayList<>();
        for(int c=0;c<n;c++) path.add(new Point(ring+c,ring));
        for(int r=1;r<n;r++) path.add(new Point(ring+n-1,ring+r));
        for(int c=n-2;c>=0;c--) path.add(new Point(ring+c,ring+n-1));
        for(int r=n-2;r>=1;r--) path.add(new Point(ring,ring+r));
        return path;
    }

    public static List<Point> innerPath(int offset) {
        List<Point> path = new ArrayList<>();
        for (int c = 1; c <= 5; c++) path.add(new Point(c, 6));
        for (int r = 5; r >= 0; r--) path.add(new Point(6, r));
        path.add(new Point(7, 0));
        path.add(new Point(8, 0));
        for (int r = 1; r <= 5; r++) path.add(new Point(8, r));
        for (int c = 9; c <= 14; c++) path.add(new Point(c, 6));
        path.add(new Point(14, 7));
        path.add(new Point(14, 8));
        for (int c = 13; c >= 9; c--) path.add(new Point(c, 8));
        for (int r = 9; r <= 14; r++) path.add(new Point(8, r));
        path.add(new Point(7, 14));
        path.add(new Point(6, 14));
        for (int r = 13; r >= 9; r--) path.add(new Point(6, r));
        for (int c = 5; c >= 0; c--) path.add(new Point(c, 8));
        path.add(new Point(0, 7));
        path.add(new Point(0, 6));
        for (Point point : path) point.translate(offset, offset);
        return path;
    }
}
