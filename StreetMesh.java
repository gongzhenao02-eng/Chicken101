import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Offline, spatially batched geometry in the same coordinates as the collision map. */
final class StreetMesh {
    static final List<StreetMesh> CELLS = load();
    final float[] x, y, height;
    final char[] indices;
    final int[] colors;
    final double centerX, centerY, radius;

    private StreetMesh(DataInputStream in,int vertices, java.awt.Shape library,
                       java.awt.geom.AffineTransform libraryTransform) throws IOException {
        int faces=in.readInt();
        if(vertices<1 || vertices>65535 || faces<1 || faces>150000)throw new IOException("Invalid street mesh");
        x=new float[vertices]; y=new float[vertices]; height=new float[vertices];
        double minX=Double.POSITIVE_INFINITY,minY=minX,maxX=-minX,maxY=-minX;
        for(int i=0;i<vertices;i++){
            double east=in.readShort()/48.,up=in.readShort()/48.,south=in.readShort()/48.;
            var p=ModelCoordinateMapper.point(east,-south);
            if (library.intersects(p.x - .55, p.y - .55, 1.1, 1.1)) {
                libraryTransform.transform(p, p);
                up *= libraryTransform.getScaleX();
            }
            x[i]=(float)p.x; y[i]=(float)p.y; height[i]=(float)(up*ModelCoordinateMapper.SCALE);
            minX=Math.min(minX,p.x);maxX=Math.max(maxX,p.x);
            minY=Math.min(minY,p.y);maxY=Math.max(maxY,p.y);
        }
        centerX=(minX+maxX)*.5;centerY=(minY+maxY)*.5;radius=Math.hypot(maxX-minX,maxY-minY)*.5;
        indices=new char[faces*3];colors=new int[faces];
        for(int i=0;i<faces;i++){
            for(int j=0;j<3;j++)indices[i*3+j]=in.readChar();
            colors[i]=in.readInt();
        }
    }
    private static List<StreetMesh> load(){
        String root="data/campus-model/street/";
        List<StreetMesh> cells=new ArrayList<>();
        var library = CampusGeometryData.originalLibraryOutline();
        var libraryTransform = LibraryPaving.assemblyTransform();
        try(var list=new BufferedReader(new InputStreamReader(GameAssets.open(root+"batches.txt"),StandardCharsets.US_ASCII))){
            for(String name;(name=list.readLine())!=null;){
                try(var in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(GameAssets.open(root+name))))){
                    while(true){
                        int vertices;
                        try{vertices=in.readInt();}catch(EOFException end){break;}
                        cells.add(new StreetMesh(in,vertices,library,libraryTransform));
                    }
                }
            }
        }catch(IOException e){throw new UncheckedIOException("Cannot read bundled street geometry",e);}
        return List.copyOf(cells);
    }
}
