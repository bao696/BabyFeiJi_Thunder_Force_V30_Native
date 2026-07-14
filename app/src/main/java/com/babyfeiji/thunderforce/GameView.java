package com.babyfeiji.thunderforce;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.media.*;
import android.view.*;
import java.util.*;

public class GameView extends SurfaceView implements Runnable, SurfaceHolder.Callback {
    private Thread thread; private volatile boolean running;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random rnd = new Random();
    private final ArrayList<Bullet> bullets = new ArrayList<>();
    private final ArrayList<Bullet> enemyBullets = new ArrayList<>();
    private final ArrayList<Enemy> enemies = new ArrayList<>();
    private final ArrayList<Particle> particles = new ArrayList<>();
    private Bitmap[] ships = new Bitmap[5], bgs = new Bitmap[5], bosses = new Bitmap[5];
    private Bitmap enemy, elite, coin, heal;
    private SoundPool soundPool; private int sShoot,sBoom,sHit,sPower,sWarn;
    private MediaPlayer bgm;
    private float px,py; private int hp=100,maxHp=100,score=0,coinsEarned=0,combo=0,maxCombo=0;
    private int level=0, ship=0, wave=0, bombs=3, shields=2; private long shieldUntil=0,lastFire=0,lastSpawn=0;
    private boolean bossActive=false, gameOver=false, victory=false;
    private Enemy boss;
    private SharedPreferences prefs;
    private int totalCoins, unlockedShips, unlockedLevels, powerLv, armorLv, speedLv;
    private enum Mode { MENU, HANGAR, LEVELS, PLAY, RESULT, UPGRADE }
    private Mode mode = Mode.MENU;

    public GameView(Context c) {
        super(c); getHolder().addCallback(this); setFocusable(true);
        prefs=c.getSharedPreferences("bfj_v30",0);
        totalCoins=prefs.getInt("coins",1500); unlockedShips=prefs.getInt("ships",1);
        unlockedLevels=prefs.getInt("levels",1); powerLv=prefs.getInt("power",1);
        armorLv=prefs.getInt("armor",1); speedLv=prefs.getInt("speed",1);
        loadBitmaps(); loadAudio(c);
    }

    private void loadBitmaps() {
        int[] sr={R.drawable.ship_1,R.drawable.ship_2,R.drawable.ship_3,R.drawable.ship_4,R.drawable.ship_5};
        int[] br={R.drawable.bg_1,R.drawable.bg_2,R.drawable.bg_3,R.drawable.bg_4,R.drawable.bg_5};
        int[] bor={R.drawable.boss_1,R.drawable.boss_2,R.drawable.boss_3,R.drawable.boss_4,R.drawable.boss_5};
        for(int i=0;i<5;i++){ships[i]=load(sr[i]);bgs[i]=load(br[i]);bosses[i]=load(bor[i]);}
        enemy=load(R.drawable.enemy_normal); elite=load(R.drawable.enemy_elite);
        coin=load(R.drawable.coin); heal=load(R.drawable.heal);
    }
    private Bitmap load(int id){ return BitmapFactory.decodeResource(getResources(),id); }

    private void loadAudio(Context c){
        soundPool=new SoundPool.Builder().setMaxStreams(8).build();
        sShoot=soundPool.load(c,R.raw.shoot,1); sBoom=soundPool.load(c,R.raw.explosion,1);
        sHit=soundPool.load(c,R.raw.hit,1); sPower=soundPool.load(c,R.raw.powerup,1); sWarn=soundPool.load(c,R.raw.warning,1);
    }

    private void playBgm(){
        if(bgm!=null){bgm.stop();bgm.release();}
        int[] ids={R.raw.bgm_1,R.raw.bgm_2,R.raw.bgm_3,R.raw.bgm_4,R.raw.bgm_5};
        bgm=MediaPlayer.create(getContext(),ids[level]); bgm.setLooping(true); bgm.setVolume(.35f,.35f); bgm.start();
    }

    @Override public void surfaceCreated(SurfaceHolder h){ resumeGame(); }
    @Override public void surfaceChanged(SurfaceHolder h,int f,int w,int he){}
    @Override public void surfaceDestroyed(SurfaceHolder h){ pauseGame(); }

    public void resumeGame(){ if(running)return; running=true; thread=new Thread(this); thread.start(); if(bgm!=null && mode==Mode.PLAY)bgm.start(); }
    public void pauseGame(){ running=false; if(thread!=null)try{thread.join(300);}catch(Exception ignored){} if(bgm!=null)bgm.pause(); }

    @Override public void run(){
        long last=System.nanoTime();
        while(running){
            long now=System.nanoTime(); float dt=Math.min(2f,(now-last)/16_666_667f); last=now;
            update(dt); Canvas c=null;
            try{ c=getHolder().lockCanvas(); if(c!=null)drawAll(c); } finally { if(c!=null)getHolder().unlockCanvasAndPost(c); }
        }
    }

    private void update(float dt){
        if(mode!=Mode.PLAY || gameOver)return;
        long now=System.currentTimeMillis();
        if(now-lastFire > Math.max(90,230-speedLv*12)){ fire(); lastFire=now; }
        if(!bossActive && wave<8+level*2 && now-lastSpawn > Math.max(450,1100-level*80)){
            spawnWave(); lastSpawn=now;
        }
        if(!bossActive && wave>=8+level*2 && enemies.isEmpty()){ spawnBoss(); }

        for(Bullet b:bullets){b.x+=b.vx*dt;b.y+=b.vy*dt;}
        for(Bullet b:enemyBullets){b.x+=b.vx*dt;b.y+=b.vy*dt;}
        for(Enemy e:enemies){
            e.y+=e.vy*dt; e.x+=(float)Math.sin((System.currentTimeMillis()+e.seed)/450.0)*e.vx*dt;
            if(now-e.lastShot>900+rnd.nextInt(800)){ enemyBullets.add(new Bullet(e.x,e.y,0,5+level*.4f,10,8)); e.lastShot=now; }
        }
        if(bossActive && boss!=null){
            boss.x=getWidth()/2f+(float)Math.sin(now/700.0)*getWidth()*.28f;
            if(now-boss.lastShot>600-level*50){
                for(int i=-2;i<=2;i++) enemyBullets.add(new Bullet(boss.x,boss.y+70,i*1.4f,4+level*.3f,12,10));
                boss.lastShot=now;
            }
        }

        Iterator<Bullet> bit=bullets.iterator();
        while(bit.hasNext()){
            Bullet b=bit.next(); boolean remove=b.y<-60;
            if(!remove){
                for(Enemy e:enemies) if(!e.dead && hit(b.x,b.y,b.r,e.x,e.y,e.r)){ e.hp-=b.damage; burst(b.x,b.y,8,Color.CYAN); remove=true; if(e.hp<=0)kill(e); break; }
                if(!remove && bossActive && boss!=null && hit(b.x,b.y,b.r,boss.x,boss.y,boss.r)){boss.hp-=b.damage;burst(b.x,b.y,8,Color.YELLOW);remove=true;if(boss.hp<=0)killBoss();}
            }
            if(remove)bit.remove();
        }
        enemies.removeIf(e->e.dead || e.y>getHeight()+100);

        Iterator<Bullet> eit=enemyBullets.iterator();
        while(eit.hasNext()){
            Bullet b=eit.next(); boolean rem=b.y>getHeight()+50;
            if(!rem && hit(b.x,b.y,b.r,px,py,38)){ rem=true; damage(b.damage); }
            if(rem)eit.remove();
        }

        for(Particle q:particles){q.x+=q.vx*dt;q.y+=q.vy*dt;q.life-=dt;}
        particles.removeIf(q->q.life<=0);
    }

    private void fire(){
        soundPool.play(sShoot,.25f,.25f,1,0,1);
        int dmg=12+powerLv*4;
        if(ship==0){ bullets.add(new Bullet(px-14,py-55,0,-14,6,dmg)); bullets.add(new Bullet(px+14,py-55,0,-14,6,dmg)); }
        else if(ship==1){ bullets.add(new Bullet(px,py-60,0,-19,9,dmg*2)); }
        else if(ship==2){ for(int i=-2;i<=2;i++)bullets.add(new Bullet(px,py-50,i*2.2f,-13,6,dmg));}
        else if(ship==3){ bullets.add(new Bullet(px-18,py-45,-1,-12,10,dmg+8));bullets.add(new Bullet(px+18,py-45,1,-12,10,dmg+8));}
        else { for(int i=-1;i<=1;i++)bullets.add(new Bullet(px,py-50,i*1.5f,-16,7,dmg+5));}
    }

    private void spawnWave(){
        wave++; int n=3+wave/2+level;
        for(int i=0;i<n;i++){ boolean el=rnd.nextFloat()<.2f; enemies.add(new Enemy(50+rnd.nextInt(Math.max(1,getWidth()-100)),-80-i*70,el)); }
    }
    private void spawnBoss(){
        bossActive=true; soundPool.play(sWarn,.7f,.7f,1,0,1);
        boss=new Enemy(getWidth()/2f,170,false);boss.boss=true;boss.r=95;boss.hp=boss.maxHp=900+level*500;
    }
    private void kill(Enemy e){
        e.dead=true; combo++; maxCombo=Math.max(maxCombo,combo); score+=(int)(100*(1+Math.min(combo,20)*.05)); coinsEarned+=rnd.nextFloat()<.25f?5:0;
        burst(e.x,e.y,24,Color.MAGENTA); soundPool.play(sBoom,.35f,.35f,1,0,1);
    }
    private void killBoss(){
        bossActive=false; burst(boss.x,boss.y,90,Color.YELLOW); soundPool.play(sBoom,.9f,.9f,1,0,1);
        score+=5000;coinsEarned+=250;victory=true;gameOver=true;saveProgress();mode=Mode.RESULT;
    }
    private void damage(int n){
        if(System.currentTimeMillis()<shieldUntil)return;
        hp-=n; combo=0; burst(px,py,20,Color.WHITE); soundPool.play(sHit,.5f,.5f,1,0,1);
        if(hp<=0){gameOver=true;victory=false;saveProgress();mode=Mode.RESULT;}
    }
    private void burst(float x,float y,int n,int color){for(int i=0;i<n;i++){double a=rnd.nextDouble()*Math.PI*2;float v=1+rnd.nextFloat()*8;particles.add(new Particle(x,y,(float)Math.cos(a)*v,(float)Math.sin(a)*v,20+rnd.nextFloat()*25,color));}}

    private void startGame(){
        mode=Mode.PLAY; bullets.clear();enemyBullets.clear();enemies.clear();particles.clear();boss=null;bossActive=false;gameOver=false;victory=false;
        score=coinsEarned=combo=maxCombo=wave=0;bombs=3;shields=2;maxHp=100+(armorLv-1)*14;hp=maxHp;px=getWidth()/2f;py=getHeight()*.82f;playBgm();
    }

    private void saveProgress(){
        totalCoins+=coinsEarned;
        if(victory){unlockedLevels=Math.max(unlockedLevels,Math.min(5,level+2));unlockedShips=Math.max(unlockedShips,Math.min(5,level+2));}
        prefs.edit().putInt("coins",totalCoins).putInt("ships",unlockedShips).putInt("levels",unlockedLevels).putInt("power",powerLv).putInt("armor",armorLv).putInt("speed",speedLv).apply();
        if(bgm!=null){bgm.stop();bgm.release();bgm=null;}
    }

    private void drawAll(Canvas c){
        if(mode==Mode.PLAY) drawGame(c);
        else if(mode==Mode.MENU) drawMenu(c);
        else if(mode==Mode.HANGAR) drawHangar(c);
        else if(mode==Mode.LEVELS) drawLevels(c);
        else if(mode==Mode.UPGRADE) drawUpgrade(c);
        else drawResult(c);
    }

    private void drawBg(Canvas c, Bitmap b){ c.drawBitmap(b,null,new Rect(0,0,getWidth(),getHeight()),p); }

    private void drawMenu(Canvas c){
        drawBg(c,bgs[0]); p.setTextAlign(Paint.Align.CENTER); p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setColor(Color.rgb(255,216,90));p.setTextSize(76);c.drawText("肥吉雷霆戰機",getWidth()/2f,getHeight()*.28f,p);
        p.setColor(Color.CYAN);p.setTextSize(26);c.drawText("NATIVE ULTIMATE",getWidth()/2f,getHeight()*.33f,p);
        drawButton(c,"立即出擊",getHeight()*.50f,Color.rgb(245,190,55));
        drawButton(c,"戰機機庫",getHeight()*.61f,Color.rgb(30,65,110));
        drawButton(c,"強化中心",getHeight()*.72f,Color.rgb(30,65,110));
        p.setColor(Color.WHITE);p.setTextSize(22);c.drawText("金幣 "+totalCoins+"｜戰機 "+unlockedShips+"/5｜戰區 "+unlockedLevels+"/5",getWidth()/2f,getHeight()*.87f,p);
    }
    private void drawHangar(Canvas c){
        drawBg(c,bgs[3]);p.setTextAlign(Paint.Align.CENTER);p.setColor(Color.YELLOW);p.setTextSize(58);c.drawText("戰機機庫",getWidth()/2f,100,p);
        RectF card=new RectF(45,160,getWidth()-45,getHeight()-210);p.setColor(Color.argb(215,8,22,45));c.drawRoundRect(card,35,35,p);
        RectF dst=new RectF(getWidth()/2f-170,220,getWidth()/2f+170,560);c.drawBitmap(ships[ship],null,dst,p);
        String[] names={"黃金肥吉號","極光雷射號","暴風散彈號","獵犬導彈號","天神鏈雷號"};
        p.setColor(Color.WHITE);p.setTextSize(44);c.drawText(names[ship],getWidth()/2f,650,p);
        p.setTextSize(26);p.setColor(Color.CYAN);c.drawText(ship<unlockedShips?"已解鎖":"尚未解鎖",getWidth()/2f,700,p);
        drawButton(c,"◀ 切換戰機 ▶",getHeight()-300,Color.rgb(30,65,110));drawButton(c,"選擇此戰機",getHeight()-190,Color.rgb(245,190,55));
    }
    private void drawLevels(Canvas c){
        drawBg(c,bgs[4]);p.setTextAlign(Paint.Align.CENTER);p.setColor(Color.YELLOW);p.setTextSize(56);c.drawText("選擇戰區",getWidth()/2f,100,p);
        String[] names={"霓虹都市","沙海風暴","極地禁區","星際堡壘","暗黑母艦"};
        for(int i=0;i<5;i++){float y=190+i*180;p.setColor(i<unlockedLevels?Color.argb(220,12,35,70):Color.argb(120,30,30,35));c.drawRoundRect(new RectF(55,y,getWidth()-55,y+135),25,25,p);p.setColor(Color.WHITE);p.setTextSize(34);c.drawText("第 "+(i+1)+" 關｜"+names[i],getWidth()/2f,y+58,p);p.setTextSize(22);p.setColor(i<unlockedLevels?Color.CYAN:Color.GRAY);c.drawText(i<unlockedLevels?"點擊出擊":"鎖定",getWidth()/2f,y+100,p);}
    }
    private void drawUpgrade(Canvas c){
        drawBg(c,bgs[2]);p.setTextAlign(Paint.Align.CENTER);p.setColor(Color.YELLOW);p.setTextSize(56);c.drawText("強化中心",getWidth()/2f,100,p);
        p.setColor(Color.WHITE);p.setTextSize(30);c.drawText("持有金幣："+totalCoins,getWidth()/2f,160,p);
        drawUpgradeRow(c,"火力",powerLv,270);drawUpgradeRow(c,"裝甲",armorLv,470);drawUpgradeRow(c,"射速",speedLv,670);
        drawButton(c,"返回基地",getHeight()-170,Color.rgb(30,65,110));
    }
    private void drawUpgradeRow(Canvas c,String name,int lv,float y){
        p.setColor(Color.argb(220,8,22,45));c.drawRoundRect(new RectF(60,y,getWidth()-60,y+140),25,25,p);
        p.setColor(Color.WHITE);p.setTextSize(34);c.drawText(name+" Lv."+lv,getWidth()/2f,y+52,p);p.setTextSize(24);p.setColor(Color.CYAN);c.drawText("升級費用 "+(lv*300)+" 金幣",getWidth()/2f,y+100,p);
    }
    private void drawResult(Canvas c){
        drawBg(c,bgs[level]);p.setTextAlign(Paint.Align.CENTER);p.setColor(victory?Color.YELLOW:Color.RED);p.setTextSize(64);c.drawText(victory?"任務完成！":"戰機墜毀",getWidth()/2f,280,p);
        p.setColor(Color.WHITE);p.setTextSize(34);c.drawText("分數 "+score,getWidth()/2f,390,p);c.drawText("獲得金幣 "+coinsEarned,getWidth()/2f,450,p);c.drawText("最高連擊 "+maxCombo,getWidth()/2f,510,p);
        drawButton(c,"再次出擊",690,Color.rgb(245,190,55));drawButton(c,"返回基地",820,Color.rgb(30,65,110));
    }
    private void drawButton(Canvas c,String s,float y,int color){p.setColor(color);c.drawRoundRect(new RectF(getWidth()*.15f,y,getWidth()*.85f,y+90),28,28,p);p.setColor(Color.WHITE);p.setTextSize(34);p.setTextAlign(Paint.Align.CENTER);c.drawText(s,getWidth()/2f,y+58,p);}

    private void drawGame(Canvas c){
        drawBg(c,bgs[level]);
        for(Bullet b:bullets){p.setColor(Color.CYAN);c.drawCircle(b.x,b.y,b.r,p);}
        for(Bullet b:enemyBullets){p.setColor(Color.RED);c.drawCircle(b.x,b.y,b.r,p);}
        for(Enemy e:enemies){Bitmap bm=e.elite?elite:enemy;RectF d=new RectF(e.x-e.r,e.y-e.r,e.x+e.r,e.y+e.r);c.drawBitmap(bm,null,d,p);}
        if(bossActive&&boss!=null){RectF d=new RectF(boss.x-170,boss.y-110,boss.x+170,boss.y+110);c.drawBitmap(bosses[level],null,d,p);p.setColor(Color.DKGRAY);c.drawRect(60,50,getWidth()-60,75,p);p.setColor(Color.RED);c.drawRect(60,50,60+(getWidth()-120)*(boss.hp/(float)boss.maxHp),75,p);}
        for(Particle q:particles){p.setColor(q.color);p.setAlpha((int)(255*Math.min(1,q.life/30f)));c.drawCircle(q.x,q.y,4,p);}p.setAlpha(255);
        RectF pd=new RectF(px-70,py-70,px+70,py+70);c.drawBitmap(ships[ship],null,pd,p);
        if(System.currentTimeMillis()<shieldUntil){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(6);p.setColor(Color.CYAN);c.drawCircle(px,py,85,p);p.setStyle(Paint.Style.FILL);}
        p.setTextAlign(Paint.Align.LEFT);p.setColor(Color.WHITE);p.setTextSize(26);c.drawText("SCORE "+score,25,115,p);c.drawText("COIN "+coinsEarned,25,150,p);c.drawText("COMBO x"+combo,25,185,p);
        p.setColor(Color.DKGRAY);c.drawRect(getWidth()-300,110,getWidth()-30,132,p);p.setColor(Color.GREEN);c.drawRect(getWidth()-300,110,getWidth()-300+270*(hp/(float)maxHp),132,p);
        p.setTextAlign(Paint.Align.CENTER);p.setTextSize(22);p.setColor(Color.WHITE);c.drawText("💥 "+bombs,getWidth()-90,getHeight()-170,p);c.drawText("🛡 "+shields,getWidth()-90,getHeight()-90,p);
    }

    @Override public boolean onTouchEvent(MotionEvent e){
        if(e.getAction()!=MotionEvent.ACTION_DOWN && e.getAction()!=MotionEvent.ACTION_MOVE)return true;
        float x=e.getX(), y=e.getY();
        if(mode==Mode.PLAY){
            if(x>getWidth()-180 && y>getHeight()-230){
                if(y<getHeight()-130 && bombs>0){bombs--;enemyBullets.clear();for(Enemy en:enemies){en.hp-=160;if(en.hp<=0)kill(en);}if(boss!=null){boss.hp-=220;if(boss.hp<=0)killBoss();}}
                else if(shields>0){shields--;shieldUntil=System.currentTimeMillis()+5000;soundPool.play(sPower,.5f,.5f,1,0,1);}
            }else{px=Math.max(70,Math.min(getWidth()-70,x));py=Math.max(getHeight()*.35f,Math.min(getHeight()-90,y));}
        } else if(mode==Mode.MENU && e.getAction()==MotionEvent.ACTION_DOWN){
            if(y>getHeight()*.50f&&y<getHeight()*.50f+90)mode=Mode.LEVELS;
            else if(y>getHeight()*.61f&&y<getHeight()*.61f+90)mode=Mode.HANGAR;
            else if(y>getHeight()*.72f&&y<getHeight()*.72f+90)mode=Mode.UPGRADE;
        } else if(mode==Mode.HANGAR && e.getAction()==MotionEvent.ACTION_DOWN){
            if(y>getHeight()-300&&y<getHeight()-210)ship=(ship+1)%5;
            else if(y>getHeight()-190&&y<getHeight()-100 && ship<unlockedShips)mode=Mode.LEVELS;
        } else if(mode==Mode.LEVELS && e.getAction()==MotionEvent.ACTION_DOWN){
            for(int i=0;i<5;i++){float yy=190+i*180;if(y>yy&&y<yy+135&&i<unlockedLevels){level=i;startGame();}}
        } else if(mode==Mode.UPGRADE && e.getAction()==MotionEvent.ACTION_DOWN){
            if(y>270&&y<410)upgrade("power");else if(y>470&&y<610)upgrade("armor");else if(y>670&&y<810)upgrade("speed");else if(y>getHeight()-170)mode=Mode.MENU;
        } else if(mode==Mode.RESULT && e.getAction()==MotionEvent.ACTION_DOWN){
            if(y>690&&y<780)startGame();else if(y>820&&y<910)mode=Mode.MENU;
        }
        return true;
    }

    private void upgrade(String k){
        int lv=k.equals("power")?powerLv:k.equals("armor")?armorLv:speedLv;int cost=lv*300;
        if(totalCoins>=cost&&lv<10){totalCoins-=cost;if(k.equals("power"))powerLv++;else if(k.equals("armor"))armorLv++;else speedLv++;soundPool.play(sPower,.6f,.6f,1,0,1);prefs.edit().putInt("coins",totalCoins).putInt("power",powerLv).putInt("armor",armorLv).putInt("speed",speedLv).apply();}
    }
    private boolean hit(float ax,float ay,float ar,float bx,float by,float br){float dx=ax-bx,dy=ay-by;return dx*dx+dy*dy<(ar+br)*(ar+br);}
    static class Bullet{float x,y,vx,vy,r;int damage;Bullet(float x,float y,float vx,float vy,float r,int d){this.x=x;this.y=y;this.vx=vx;this.vy=vy;this.r=r;damage=d;}}
    class Enemy{float x,y,vx,vy,r=48;int hp,maxHp;boolean elite,boss,dead;long lastShot,seed;Enemy(float x,float y,boolean el){this.x=x;this.y=y;elite=el;vx=.5f+rnd.nextFloat();vy=2.2f+level*.25f;hp=maxHp=el?90+level*20:45+level*12;seed=rnd.nextInt(9999);}}
    static class Particle{float x,y,vx,vy,life;int color;Particle(float x,float y,float vx,float vy,float l,int c){this.x=x;this.y=y;this.vx=vx;this.vy=vy;life=l;color=c;}}
}
