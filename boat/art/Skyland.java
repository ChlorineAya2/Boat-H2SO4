import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.io.*;
import javax.imageio.*;
import java.util.*;
import java.util.List;

// Original orthographic voxel illustration for Boat_H2SO4. Run from the project root.
class Skyland {
    record Cell(int x,int y,int z) {}
    Map<Cell,Integer> blocks=new HashMap<>();
    Random r=new Random(41877);
    void put(int x,int y,int z,int c){blocks.put(new Cell(x,y,z),c);}
    int pick(int... colors){return colors[r.nextInt(colors.length)];}
    void fill(int x,int y,int z,int w,int d,int h,int...colors){
        for(int a=x;a<x+w;a++)for(int b=y;b<y+d;b++)for(int k=z;k<z+h;k++)put(a,b,k,pick(colors));
    }
    void pine(int x,int y,int z,int height){
        fill(x,y,z,1,1,height-2,0x734734);
        for(int l=0;l<4;l++){
            int width=Math.max(1,(int)(height*.24-l*.67));
            int level=z+height-1-(3-l)*(height-3)/4;
            for(int i=-width;i<=width;i++)for(int j=-width;j<=width;j++){
                if(Math.abs(i)+Math.abs(j)>width*1.56)continue;
                int c=pick(0x197968,0x218763,0x22916a,0x238663);
                put(x+i,y+j,level,shade(c,.86+.08*l));
                if(Math.abs(i)+Math.abs(j)<width*1.15)put(x+i,y+j,level+1,shade(c,1.01+.07*l));
            }
        }
        put(x,y,z+height+1,0x67c574);
    }
    void build(){
        for(int x=-13;x<=13;x++)for(int y=-13;y<=13;y++){
            double radius=Math.sqrt(x*x+y*y);
            if(radius>12.1+r.nextDouble()*1.55)continue;
            int depth=(int)(1+(14-radius)*.8+r.nextDouble()*3);
            int top=x+y< -10?2:x+y< -6?1:0;
            if(x>=-6&&x<=4&&y>=-6&&y<=2)top=0;
            for(int z=-depth;z<=top;z++){
                put(x,y,z,z==top?pick(0x88c94c,0x91ce51,0x98d956,0xa5da5a,0x86cd54)
                    :z==top-1?pick(0x65a043,0x6fab48,0x709b41)
                    :z>top-4?pick(0xc68850,0xc47b43,0xae693c,0xcf9054)
                    :pick(0x748796,0x8293a4,0x718797,0x627686,0x647281));
            }
            if(x>5||y>3){
                if(r.nextFloat()<.18)put(x,y,top+1,pick(0x78b438,0x65a83f,0x97d245));
            }
        }
        for(int i=0;i<15;i++){
            int y=4-i/5;
            for(int j=y-2;j<=y+1;j++){
                if(i<5)continue;
                for(int k=1;k<=3;k++)blocks.remove(new Cell(i,j,k));
                for(int k=0;k>=(i>=13?-10-r.nextInt(4):0);k--)
                    put(i,j,k,k==0?pick(0x53dce8,0x5ddfe4,0x69e7ea):pick(0x3ec8e6,0x54d4f0,0x80e7ed));
            }
        }
        for(int i=3;i<12;i++)for(int j=-3;j<=-1;j++)
            if(blocks.containsKey(new Cell(j,i,0)))put(j,i,0,pick(0xe6b868,0xdeb265,0xf6cc7a));
        for(int j=0;j<6;j++){
            put(-2-j,6+j%2,1,pick(0xfbfbde,0xff9866,0xffca35));
            put(5+j%2,6+j,1,pick(0xfffcdb,0xff7f5a,0xfde453));
        }
        pine(-10,0,2,12);pine(-7,4,1,9);pine(1,-9,2,15);
        pine(7,-6,1,11);pine(9,-3,1,7);pine(-6,-7,3,14);
        // Cabin. Eaves and an orange tiled gable.
        fill(-5,-5,1,9,8,6,0xffd58c,0xffdb9b,0xf8cd8e);
        for(int x:new int[]{-5,3})for(int y:new int[]{-5,2})fill(x,y,1,1,1,6,0x944e34);
        for(int i=0;i<4;i++){
            fill(-4+i,-5,7+i,7-i*2,8,1,0xecab5e,0xf4b96d);
        }
        fill(-2,2,1,2,1,4,0x764332);
        for(int x:new int[]{-4,1,2})fill(x,2,3,1,1,2,0xfff103);
        for(int y:new int[]{-3,0}){
            fill(3,y,3,1,2,2,0xfff103);
            fill(4,y,2,1,2,1,0xaa583a);
        }
        fill(-1,2,7,1,1,2,0xfff103);
        for(int i=-6;i<=6;i++){
            int z=12-Math.abs(i);
            fill(i-1,-6,z-1,1,11,1,0x984338);
            fill(i-1,-6,z,1,11,1,0xfb683c,0xf76c38,0xff8743,0xeb5e38);
        }
        fill(1,-5,9,2,2,5,0x916d5e,0x805854);fill(1,-5,14,2,2,1,0xb4785c);
        for(int[] a:new int[][]{{-13,8,-3},{-14,10,-6},{9,-13,-4},{8,-12,-8},{7,14,-4},{-8,13,-8}}){
            int x=a[0],y=a[1],z=a[2],w=r.nextInt(2)+1;
            fill(x,y,z,w,w,2,0x8b9398,0x6f8398);fill(x,y,z+2,w,w,1,0x94cd46);
        }
    }
    static int shade(int c,double k){return tint(c,k,k,k);}
    static int tint(int c,double a,double b,double d){
        return (int)Math.min(255,(c>>16&255)*a)<<16|(int)Math.min(255,(c>>8&255)*b)<<8|(int)Math.min(255,(c&255)*d);
    }
    Graphics2D g; boolean night;
    void face(int c,double light,int...p){
        int color=c==0xfff103?(night?0xffd069:0xffed9e):
            night?tint(c,.47*light,.63*light,.92*light):shade(c,light);
        Polygon poly=new Polygon();
        for(int k=0;k<p.length;k+=2)poly.addPoint(p[k],p[k+1]);
        g.setColor(new Color(color));g.draw(poly);g.fill(poly);
    }
    void render(boolean dark,String f)throws Exception{
        night=dark;
        BufferedImage im=new BufferedImage(1440,1440,BufferedImage.TYPE_INT_ARGB);
        g=im.createGraphics();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.translate(720,766);
        List<Cell> cells=new ArrayList<>(blocks.keySet());
        cells.sort(Comparator.comparingInt(c->c.x+c.y+c.z));
        for(Cell v:cells){
            int x=v.x,y=v.y,z=v.z,c=blocks.get(v),a=(x-y)*25,b=(x+y)*12-z*26;
            g.translate(a,b);
            if(!blocks.containsKey(new Cell(x+1,y,z)))face(c,.66,0,24,25,12,25,38,0,50);
            if(!blocks.containsKey(new Cell(x,y+1,z)))face(c,.86,0,24,-25,12,-25,38,0,50);
            if(!blocks.containsKey(new Cell(x,y,z+1))){
                boolean shade=blocks.containsKey(new Cell(x-1,y,z+1))||blocks.containsKey(new Cell(x,y-1,z+1));
                face(c,shade?.87:1.08,0,0,-25,12,0,24,25,12);
            }
            g.translate(-a,-b);
        }
        g.dispose();ImageIO.write(im,"png",new File(f));
    }
    public static void main(String[]args)throws Exception{
        Skyland land=new Skyland();land.build();
        land.render(false,"multi/art/grove.png");land.render(true,"multi/art/grove-night.png");
    }
}
