package com.stellarclient.practice.dojo;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.function.Supplier;

/**
 * Stellar Orbit's themed courses, beyond the hub: four parkour courses (Starfall, Outer Space, Rooftops, Ancient
 * City) and two ice-boat races (Sakura Circuit, Summit Descent). Each is its own floating map in a row at z -1536,
 * 1024 apart, placed on empty ground the first time you go there (OrbitMaps.Site, listed in stellar_maps.txt like
 * the fight maps). OrbitTrial runs them (mode 3): checkpoints, a clock, a boss bar and your best time, which is kept
 * in course_best.txt.
 *
 * A course is a builder's plan in local coordinates (from the map's centre): ParkourMaps lays a line of pads with a
 * checkpoint platform every few jumps, RaceMaps a track of ice with gates. The plan is cheap and the same every
 * time, so it is made at start-up; the blocks are only drawn when the map is placed.
 */
final class OrbitCourses {
 private OrbitCourses(){}
 /** The row the courses sit in. */
 static final int Z=-1536;
 static final String BEST="course_best.txt";

 /** One course; every point is in world coordinates. */
 static final class Course {
  final String id,title,kind,blurb;
  final boolean boat;
  final int cx,cz,r,version;
  /**
   * Checkpoints in order, the start first and the finish last: {x, feet y, z, yaw, floor, radius}. Parkour: the
   * pad's centre block (you are on it within radius blocks); a race: the gate's centre (within radius). Below
   * floor you go back to the last checkpoint.
   */
  final int[][] points;
  /** Jump Boost level on the course (0 none). */
  final int jump;
  /** Night Vision on the course. */
  final boolean night;
  /** Launch pads: {x, y, z (the pad block), vx, vy, vz (velocity x 1000)}. */
  final int[][] lifts;
  /** The boat: oak, spruce or cherry. */
  final String wood;
  final Supplier<MapCanvas> draw;
  Course(String id,String title,String kind,String blurb,boolean boat,int cx,int r,int version,int[][] points,int jump,boolean night,int[][] lifts,String wood,Supplier<MapCanvas> draw){
   this.id=id;this.title=title;this.kind=kind;this.blurb=blurb;this.boat=boat;this.cx=cx;this.cz=Z;this.r=r;this.version=version;
   this.points=points;this.jump=jump;this.night=night;this.lifts=lifts;this.wood=wood;this.draw=draw;
  }
  OrbitMaps.Site site(){
   return new OrbitMaps.Site("course_"+id,title,version,cx,cz,draw,t->{if(t.orbit!=null)t.orbit.trial.start(this);});
  }
  int checkpoints(){return points.length-1;}
 }

 private static List<Course> all;
 static synchronized List<Course> all(){
  if(all==null)all=List.of(ParkourMaps.starfall(),ParkourMaps.space(),ParkourMaps.rooftops(),ParkourMaps.ancient(),RaceMaps.sakura(),RaceMaps.summit());
  return all;
 }
 static Course get(String id){for(var c:all())if(c.id.equals(id))return c;return null;}
 static final String[] IDS={"starfall","space","rooftops","ancient","sakura","summit"};

 // ------------------------------------------------------------------ best times

 static Map<String,Integer> best(Path dir){
  var out=new HashMap<String,Integer>();
  try{
   var f=dir.resolve(BEST);
   if(Files.isRegularFile(f))for(String line:Files.readAllLines(f,StandardCharsets.UTF_8)){
    var kv=line.trim().split("\\s+");
    if(kv.length==2)try{out.put(kv[0],Integer.parseInt(kv[1]));}catch(NumberFormatException e){}
   }
  }catch(IOException e){com.stellarclient.StellarClient.LOGGER.warn("Couldn't read {}",BEST,e);}
  return out;
 }
 static void save(Path dir,Map<String,Integer> best)throws IOException{
  var lines=new ArrayList<String>();
  for(var e:new TreeMap<>(best).entrySet())lines.add(e.getKey()+" "+e.getValue());
  Files.write(dir.resolve(BEST),lines,StandardCharsets.UTF_8);
 }

 // ------------------------------------------------------------------ a parkour line

 /** Pad kinds: a block, a 2 x 2, a 3 x 3 checkpoint, the start, the finish, a launch pad, the top of a ladder. */
 static final int PAD=0,WIDE=1,CHECK=2,START=3,FINISH=4,LIFT=5,LADDER=6;
 static final int[][] DIRS={{0,-1},{1,0},{0,1},{-1,0}};

 /**
  * A parkour line in local coordinates, laid jump by jump toward waypoints: pads are {x, y, z, kind, extra}
  * (for a 2 x 2 x and z are its north-west block; a 3 x 3 is centred on x, z; a ladder top keeps its direction in
  * extra). Every jump is checked against what a sprint jump can clear (more with Jump Boost), and no pad comes
  * within reach of the head or feet on an earlier part of the line.
  */
 static final class Line {
  final List<int[]> pads=new ArrayList<>();
  final Random rnd;
  /** Jump Boost amplifier + 1 (0: none). */
  final int boost;
  /** Pads between checkpoints. */
  int every=7,since;
  Line(long seed,int x,int y,int z,int boost){rnd=new Random(seed);this.boost=boost;pads.add(new int[]{x,y,z,START,0});}
  int[] last(){return pads.get(pads.size()-1);}
  static double half(int kind){return kind==WIDE?1:kind==CHECK||kind==START||kind==FINISH?1.5:0.5;}
  static double cx(int[] p){return p[3]==WIDE?p[0]+1.0:p[0]+.5;}
  static double cz(int[] p){return p[3]==WIDE?p[2]+1.0:p[2]+.5;}
  /** The farthest gap (edge to edge) a jump of dy may have. */
  double reach(int dy){
   if(boost>0)return dy>=3?0:dy==2?2.2:dy==1?3.0:dy==0?3.6:4.0;
   return dy>=2?0:dy==1?2.0:dy==0?3.0:3.3;
  }
  /** Lays jumps toward each waypoint {x, y, z} in turn. */
  void through(int[]... waypoints){
   for(int[] w:waypoints){
    for(int guard=0;guard<60;guard++){
     var a=last();
     double d=Math.hypot(w[0]+.5-cx(a),w[2]+.5-cz(a));
     if(d<4.2&&Math.abs(w[1]-a[1])<=1)break;
     if(!step(w))break;
    }
   }
  }
  /** One jump toward w. False when no jump fits (the line stops early there). */
  boolean step(int[] w){return step(w,-1);}
  /** One jump toward w onto a pad of this kind (-1: a block, a 2 x 2, or a checkpoint when one is due). */
  boolean step(int[] w,int force){
   var a=last();
   boolean check=force<0&&++since>=every;
   for(int tries=0;tries<80;tries++){
    int kind=force>=0?force:check?CHECK:rnd.nextInt(10)<3?WIDE:PAD;
    int want=w[1]-a[1];
    int up=boost>0?2:1;
    int dy=want>0?(rnd.nextInt(10)<7?Math.min(up,want):0):want<0?(rnd.nextInt(10)<6?Math.max(-2,want):0):(rnd.nextInt(10)<2?1:rnd.nextInt(10)<2?-1:0);
    if(tries>40)dy=Math.max(-1,Math.min(dy,1));
    double gapMax=reach(dy),gapMin=Math.min(1.2,gapMax);
    double gap=gapMin+rnd.nextDouble()*(gapMax-gapMin);
    double ang=Math.atan2(w[2]+.5-cz(a),w[0]+.5-cx(a))+(rnd.nextDouble()-.5)*(tries<30?1.1:0.5);
    double h=half(a[3])+gap+half(kind);
    double tx=cx(a)+Math.cos(ang)*h,tz=cz(a)+Math.sin(ang)*h;
    int[] b=new int[]{(int)Math.floor(tx-(kind==WIDE?.5:0)),a[1]+dy,(int)Math.floor(tz-(kind==WIDE?.5:0)),kind,0};
    if(!fits(a,b))continue;
    pads.add(b);
    if(check)since=0;
    return true;
   }
   return false;
  }
  /** A jump from a to b: within reach, and clear of the rest of the line. */
  boolean fits(int[] a,int[] b){
   int dy=b[1]-a[1];
   double gx=Math.max(0,Math.abs(cx(b)-cx(a))-half(a[3])-half(b[3])),gz=Math.max(0,Math.abs(cz(b)-cz(a))-half(a[3])-half(b[3]));
   double gap=Math.hypot(gx,gz);
   if(gap>reach(dy)||gap<0.9)return false;
   for(int i=0;i<pads.size()-1;i++){
    int[] q=pads.get(i);
    double hd=Math.hypot(cx(q)-cx(b),cz(q)-cz(b))-half(q[3])-half(b[3]);
    int vy=b[1]-q[1];
    if(hd<2.6&&vy>-6&&vy<5)return false;
   }
   return true;
  }
  /** A ladder up a pillar straight ahead (the nearest of north, east, south, west). */
  void ladder(int up){
   var a=last();
   int[] d=DIRS[0];int di=0;double best=-9;
   double h=Math.atan2(0,0);
   if(pads.size()>1){var p=pads.get(pads.size()-2);h=Math.atan2(cz(a)-cz(p),cx(a)-cx(p));}
   for(int i=0;i<4;i++){double v=Math.cos(Math.atan2(DIRS[i][1],DIRS[i][0])-h);if(v>best){best=v;d=DIRS[i];di=i;}}
   // the pad's edge block on that side, then the ladder's foot just past it
   int ex,ez;
   if(a[3]==WIDE){ex=a[0]+(d[0]>0?1:0);ez=a[2]+(d[1]>0?1:0);}
   else if(a[3]==PAD||a[3]==LIFT||a[3]==LADDER){ex=a[0];ez=a[2];}
   else{ex=a[0]+d[0];ez=a[2]+d[1];}
   int bx=ex+d[0],bz=ez+d[1];
   pads.add(new int[]{bx,a[1],bz,PAD,0});
   pads.add(new int[]{bx+d[0],a[1]+up,bz+d[1],LADDER,di});
   since++;
  }
  /** The finish: a 3 x 3 platform one jump on. */
  void finish(int[] toward){
   since=99;
   if(!step(toward)){var a=last();pads.add(new int[]{a[0]+4,a[1],a[2],CHECK,0});}
   last()[3]=FINISH;
  }
  /** A launch pad here: the next jump becomes a lift up to a 3 x 3 landing up high. */
  void lift(int dx,int dy,int dz){
   step(new int[]{last()[0]+dx,last()[1],last()[2]+dz},PAD);
   var a=last();
   a[3]=LIFT;
   pads.add(new int[]{a[0]+dx,a[1]+dy,a[2]+dz,CHECK,1});
   since=0;
  }
  /** Checkpoint indexes: the start, every checkpoint platform and the finish. */
  List<Integer> checkpoints(){
   var out=new ArrayList<Integer>();
   for(int i=0;i<pads.size();i++){int k=pads.get(i)[3];if(k==START||k==CHECK||k==FINISH)out.add(i);}
   return out;
  }
 }

 /** A parkour course from a line: checkpoints with their fall floors, the launch pads' velocities. */
 static Course parkour(String id,String title,String blurb,int cx,int r,int version,Line line,int drop,int jump,boolean night,Supplier<MapCanvas> draw){
  var cps=line.checkpoints();
  int[][] points=new int[cps.size()][];
  for(int k=0;k<cps.size();k++){
   int i=cps.get(k);var p=line.pads.get(i);
   int end=k+1<cps.size()?cps.get(k+1):i;
   int low=p[1];
   for(int j=i;j<=end;j++)low=Math.min(low,line.pads.get(j)[1]);
   var n=line.pads.get(Math.min(i+1,line.pads.size()-1));
   float yaw=(float)Math.toDegrees(Math.atan2(Line.cz(n)-Line.cz(p),Line.cx(n)-Line.cx(p)))-90;
   points[k]=new int[]{p[0]+cx,p[1]+1,p[2]+Z,Math.round(yaw),low-drop+1,1};
  }
  var lifts=new ArrayList<int[]>();
  for(int i=0;i+1<line.pads.size();i++){
   var p=line.pads.get(i);if(p[3]!=LIFT)continue;
   var n=line.pads.get(i+1);
   double dx=Line.cx(n)-Line.cx(p),dz=Line.cz(n)-Line.cz(p);int dy=n[1]-p[1];
   // a straight launch: up enough to clear dy (with Jump Boost's lighter fall on top), across in about 22 ticks
   double vy=Math.sqrt(2*0.08*(dy+2.5))*1.06;
   double t=22;double k=(1-Math.pow(0.91,t))/0.09;
   lifts.add(new int[]{p[0]+cx,p[1],p[2]+Z,(int)(dx/k*1000),(int)(vy*1000),(int)(dz/k*1000)});
  }
  return new Course(id,title,"parkour",blurb,false,cx,r,version,points,jump,night,lifts.toArray(new int[0][]),"oak",draw);
 }

 // ------------------------------------------------------------------ painting helpers shared by the course maps

 /** Clears a walkway of air along the line (so scenery never blocks a jump): three high, between each pair of pads. */
 static void clearAir(MapCanvas c,Line line){
  for(int i=0;i+1<line.pads.size();i++){
   var a=line.pads.get(i);var b=line.pads.get(i+1);
   if(b[3]==LADDER)continue;
   double ax=Line.cx(a),az=Line.cz(a),bx=Line.cx(b),bz=Line.cz(b);
   int top=Math.max(a[1],b[1])+(a[3]==LIFT?b[1]-a[1]+3:2);
   int from=Math.min(a[1],b[1]);
   for(double s=0;s<=1.0001;s+=0.05){
    double x=ax+(bx-ax)*s,z=az+(bz-az)*s;
    for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
     int gx=(int)Math.floor(x+dx*.7),gz=(int)Math.floor(z+dz*.7);
     for(int yy=from+1;yy<=top+2;yy++){
      // the ledges you leave from and land on stay: blocks level with a pad, right beside it
      if(yy<=b[1]&&Math.hypot(gx+.5-bx,gz+.5-bz)<Line.half(b[3])+1.3)continue;
      if(yy<=a[1]&&Math.hypot(gx+.5-ax,gz+.5-az)<Line.half(a[3])+1.3)continue;
      if(yy<=Math.max(a[1],b[1])&&yy<=a[1]+(b[1]-a[1])*s)continue;
      c.set(gx,yy,gz,"air");
     }
    }
   }
  }
 }
 /** The cells a pad covers. */
 static List<int[]> cells(int[] p){
  var out=new ArrayList<int[]>();
  int k=p[3];
  if(k==WIDE){for(int dx=0;dx<2;dx++)for(int dz=0;dz<2;dz++)out.add(new int[]{p[0]+dx,p[2]+dz});}
  else if(k==CHECK||k==START||k==FINISH){for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)out.add(new int[]{p[0]+dx,p[2]+dz});}
  else out.add(new int[]{p[0],p[2]});
  return out;
 }
 /** A ladder top's pillar and ladder (the pad block itself is drawn by the course). */
 static void ladder(MapCanvas c,int[] p,String pillar){
  int[] d=DIRS[p[4]];int up=0;
  // the ladder climbs from the block before the pillar; the pillar stands from the ground of the pad before
  for(int y=p[1]-1;y>p[1]-8;y--){if(!c.air(p[0]-d[0],y,p[2]-d[1])){up=p[1]-y;break;}}
  if(up==0)up=4;
  String face=MapCanvas.SIDES[(p[4]+2)%4];
  for(int y=p[1]-up+1;y<=p[1];y++){c.set(p[0],y,p[2],pillar);c.set(p[0]-d[0],y,p[2]-d[1],"ladder[facing="+face+"]");}
 }
 /** Lantern on a post at the corner of a 3 x 3 pad farthest from both neighbours. */
 static void flag(MapCanvas c,Line line,int i,String post,String light){
  var p=line.pads.get(i);
  var a=line.pads.get(Math.max(0,i-1));var b=line.pads.get(Math.min(line.pads.size()-1,i+1));
  int bx=0,bz=0;double far=-1;
  for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1}){
   double d=Math.hypot(p[0]+sx-Line.cx(a),p[2]+sz-Line.cz(a))+Math.hypot(p[0]+sx-Line.cx(b),p[2]+sz-Line.cz(b));
   if(d>far){far=d;bx=sx;bz=sz;}
  }
  c.set(p[0]+bx,p[1]+1,p[2]+bz,post);c.set(p[0]+bx,p[1]+2,p[2]+bz,post);c.set(p[0]+bx,p[1]+3,p[2]+bz,light);
 }

 // ------------------------------------------------------------------ a race track

 /**
  * An ice track along a Catmull-Rom curve through control points {x, z} (local), closed or not. Samples every half
  * block carry {x, z, surface y, heading}; y comes from a function of the distance along the curve, so a track can
  * step down a block at a time (a boat drops a block fine, it can't climb one).
  */
 static final class Track {
  final List<double[]> s=new ArrayList<>();
  final boolean closed;
  final double length;
  Track(int[][] ctl,boolean closed,java.util.function.DoubleToIntFunction y){
   this.closed=closed;
   int n=ctl.length;double run=0;double[] prev=null;
   int segs=closed?n:n-1;
   for(int i=0;i<segs;i++){
    int[] p0=ctl[closed?(i-1+n)%n:Math.max(0,i-1)],p1=ctl[i],p2=ctl[(i+1)%n],p3=ctl[closed?(i+2)%n:Math.min(n-1,i+2)];
    double len=Math.hypot(p2[0]-p1[0],p2[1]-p1[1]);
    int parts=Math.max(2,(int)Math.ceil(len*4));
    for(int k=0;k<parts;k++){
     double t=k/(double)parts;
     double x=spline(p0[0],p1[0],p2[0],p3[0],t),z=spline(p0[1],p1[1],p2[1],p3[1],t);
     if(prev!=null){double d=Math.hypot(x-prev[0],z-prev[1]);if(d<0.5)continue;run+=d;}
     prev=new double[]{x,z,0,0,run};s.add(prev);
    }
   }
   if(!closed){int[] e=ctl[n-1];run+=Math.hypot(e[0]-prev[0],e[1]-prev[1]);prev=new double[]{e[0],e[1],0,0,run};s.add(prev);}
   length=run;
   for(int i=0;i<s.size();i++){
    var p=s.get(i);var q=s.get(closed?(i+1)%s.size():Math.min(i+1,s.size()-1));var o=s.get(closed?(i-1+s.size())%s.size():Math.max(0,i-1));
    p[2]=y.applyAsInt(p[4]);
    p[3]=Math.atan2(q[1]-o[1],q[0]-o[0]);
   }
  }
  static double spline(double p0,double p1,double p2,double p3,double t){
   return 0.5*(2*p1+(-p0+p2)*t+(2*p0-5*p1+4*p2-p3)*t*t+(-p0+3*p1-3*p2+p3)*t*t*t);
  }
  /** The sample nearest a distance along the track. */
  double[] at(double run){
   double[] best=s.get(0);
   for(var p:s)if(Math.abs(p[4]-run)<Math.abs(best[4]-run))best=p;
   return best;
  }
  static float yaw(double heading){return (float)Math.toDegrees(heading)-90;}
 }

 /**
  * The cells of a track: for every column near it, the distance to the centre line and the nearest sample. Columns
  * within half are ice, the next ring is the barrier.
  */
 static Map<Long,double[]> lay(Track tr,int reach){
  var out=new HashMap<Long,double[]>();
  for(var p:tr.s){
   int x0=(int)Math.floor(p[0]),z0=(int)Math.floor(p[1]);
   for(int dx=-reach;dx<=reach;dx++)for(int dz=-reach;dz<=reach;dz++){
    int x=x0+dx,z=z0+dz;
    double d=Math.hypot(x+.5-p[0],z+.5-p[1]);
    if(d>reach)continue;
    long k=((long)x<<32)|(z&0xffffffffL);
    var o=out.get(k);
    if(o==null||d<o[0])out.put(k,new double[]{d,p[2],p[3],p[4]});
   }
  }
  return out;
 }
 static int kx(long k){return (int)(k>>32);}
 static int kz(long k){return (int)k;}

 /** A race from a track: gates every gap blocks (the start first), the finish at the end (a closed track: the start line). */
 static Course race(String id,String title,String blurb,int cx,int r,int version,Track tr,double gap,int radius,String wood,Supplier<MapCanvas> draw){
  var pts=new ArrayList<int[]>();
  int n=(int)Math.max(3,Math.round(tr.length/gap));
  for(int i=0;i<n;i++){
   var p=tr.at(tr.length*i/n);
   pts.add(new int[]{(int)Math.floor(p[0])+cx,(int)p[2]+1,(int)Math.floor(p[1])+Z,Math.round(Track.yaw(p[3])),(int)p[2]-6,radius});
  }
  var e=tr.closed?tr.s.get(0):tr.s.get(tr.s.size()-1);
  pts.add(new int[]{(int)Math.floor(e[0])+cx,(int)e[2]+1,(int)Math.floor(e[1])+Z,Math.round(Track.yaw(e[3])),(int)e[2]-6,radius});
  // the floor of a stretch: below its lower end (a track that steps down keeps dropping toward the next gate)
  for(int i=0;i+1<pts.size();i++)pts.get(i)[4]=Math.min(pts.get(i)[1],pts.get(i+1)[1])-7;
  return new Course(id,title,"race",blurb,true,cx,r,version,pts.toArray(new int[0][]),0,false,new int[0][],wood,draw);
 }
}
