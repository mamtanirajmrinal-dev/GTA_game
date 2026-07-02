import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.AffineTransform;
import java.util.*;
import java.util.List;

public class GTA_NeonHeist extends JPanel implements Runnable, KeyListener {

    // --- SETTINGS ---
    static final int WIDTH = 1000, HEIGHT = 600;
    static final int WORLD_W = 3000, WORLD_H = 3000;
    
    // --- GAME STATES ---
    enum State { OPEN_WORLD, MISSION_1_RUBE, MISSION_2_SUBWAY, COMPLETED }
    State state = State.OPEN_WORLD;
    boolean mission1Done = false;

    // --- PLAYER (Top Down) ---
    double px = 1500, py = 1500;
    double speed = 5;
    double angle = 0;
    int health = 100;

    // --- MISSION 1 VARS (Rube Goldberg) ---
    // Basic mission-1 state
    double ballX = 50, ballY = 100, ballVx = 2, ballVy = 0;
    List<Rectangle> m1Walls = new ArrayList<>();
    Rectangle goal = new Rectangle(WIDTH - 150, HEIGHT - 150, 40, 40);
    boolean gateOpen = false;

    // --- MISSION 2 VARS (Neon Subway) ---
    double trainX = 100;
    int trainProgress = 2000; // Distance to go
    List<Rectangle> drones = new ArrayList<>();
    int droneTimer = 0;

    // --- PARTICLES & BLASTS (Your Code Integrated) ---
    class Particle { 
        double x,y,vx,vy; int life; Color col; int size; int type; // 0=Spark, 1=Smoke, 2=Fire
        Particle(double x,double y,double vx,double vy,int life,Color c,int size, int type){
            this.x=x;this.y=y;this.vx=vx;this.vy=vy;this.life=life;this.col=c;this.size=size;this.type=type;
        } 
        void update(){ 
            x+=vx; y+=vy; 
            if(type == 0) vy+=0.1; // Gravity for sparks
            else if(type == 1 || type == 2) { vy -= 0.05; vx *= 0.95; } // Smoke/Fire rises
            life--; 
        }
    }
    List<Particle> particles = new ArrayList<>();

    class Blast { 
        double x,y; double r; int life; 
        Blast(double x,double y){this.x=x;this.y=y; this.r=5; this.life=30;} 
        void update(){ r+=4; life--; }
    }
    List<Blast> blasts = new ArrayList<>();

    // --- BULLETS ---
    class Bullet { double x,y,vx,vy; int life=100; Bullet(double x,double y,double a){this.x=x;this.y=y;this.vx=Math.cos(a)*15;this.vy=Math.sin(a)*15;} void update(){x+=vx;y+=vy;life--;}}
    List<Bullet> bullets = new ArrayList<>();

    // --- INPUT ---
    boolean w,a,s,d,space;
    
    // --- CAMERA ---
    double camX, camY;

    Thread thread;

    public GTA_NeonHeist() {
        setPreferredSize(new Dimension(WIDTH, HEIGHT));
        setFocusable(true);
        addKeyListener(this);
        thread = new Thread(this);
        thread.start();
    }

    public void run() {
        while (true) {
            update();
            repaint();
            try { Thread.sleep(16); } catch (Exception e) {}
        }
    }

    void update() {
        // --- PARTICLE PHYSICS (Global) ---
        for(int i=particles.size()-1; i>=0; i--){
            Particle p = particles.get(i);
            p.update();
            if(p.life<=0) particles.remove(i);
        }
        for(int i=blasts.size()-1; i>=0; i--){
            Blast b = blasts.get(i);
            b.update();
            if(b.life<=0) blasts.remove(i);
        }

        // --- STATE MACHINE ---
        if (state == State.OPEN_WORLD) updateOpenWorld();
        else if (state == State.MISSION_1_RUBE) updateMission1();
        else if (state == State.MISSION_2_SUBWAY) updateMission2();
    }

    void updateOpenWorld() {
        if(w) py-=speed; if(s) py+=speed; if(a) px-=speed; if(d) px+=speed;
        
        // Calculate Angle based on movement
        if(w||a||s||d) {
            double dx=0, dy=0;
            if(w) dy=-1; if(s) dy=1; if(a) dx=-1; if(d) dx=1;
            angle = Math.atan2(dy, dx);
        }

        // Space to Fire (Flamethrower/Gun effect)
        if(space) {
            bullets.add(new Bullet(px, py, angle));
            // Add Muzzle Flash (Fire particles)
            for(int i=0; i<3; i++) {
                particles.add(new Particle(px + Math.cos(angle)*20, py + Math.sin(angle)*20, 
                    Math.cos(angle)*5 + (Math.random()-0.5)*2, Math.sin(angle)*5 + (Math.random()-0.5)*2,
                    20 + (int)(Math.random()*20), new Color(255, 100+ (int)(Math.random()*100), 0), 4, 2));
            }
        }
        
        // Bullet Logic
        for(int i=bullets.size()-1; i>=0; i--) {
            Bullet b = bullets.get(i);
            b.update();
            if(b.life<=0) bullets.remove(i);
        }

        // Camera Follow
        camX += (px - WIDTH/2 - camX) * 0.1;
        camY += (py - HEIGHT/2 - camY) * 0.1;

        // Trigger Mission 1 (Press R near the Blue Box at 1600, 1600)
        if (Math.hypot(px - 1600, py - 1600) < 50 && !mission1Done) {
            // Check for key press in KeyListener, but let's show visual prompt
        }
    }

    void updateMission1() {
        // SIDE SCROLLING PUZZLE
        // Gravity
        ballVy += 0.2;
        ballX += ballVx;
        ballY += ballVy;

        // Floor collision
        if(ballY > HEIGHT - 50) { ballY = HEIGHT - 50; ballVy = -ballVy * 0.6; }

        // Walls (Gates)
        // If gateOpen is FALSE, walls are solid
        if(!gateOpen) {
            for(Rectangle r : m1Walls) {
                if(r.contains(ballX, ballY)) {
                    ballVx *= -1; // Bounce
                    createExplosion(ballX, ballY, 5); // Small spark
                }
            }
        }

        // Win Condition
        if(goal.contains(ballX, ballY)) {
            mission1Done = true;
            state = State.MISSION_2_SUBWAY; // Start Mission 2 immediately
            createExplosion(WIDTH/2, HEIGHT/2, 50); // Big celebration blast
        }

        // Toggle Gate
        if(space) gateOpen = true; else gateOpen = false;
    }

    void updateMission2() {
        // NEON SUBWAY HEIST
        trainProgress-=2;
        if(trainProgress <= 0) {
            state = State.COMPLETED;
            return;
        }

        // Player is fixed on screen, background "moves"
        // Spawn Drones
        droneTimer++;
        if(droneTimer > 60) {
            drones.add(new Rectangle(WIDTH, 100 + (int)(Math.random()*300), 40, 40));
            droneTimer = 0;
        }

        // Update Drones
        for(int i=drones.size()-1; i>=0; i--) {
            Rectangle d = drones.get(i);
            d.x -= 8; // Move towards player
            if(d.x < 0) drones.remove(i); // Missed
            
            // Check Collision with Player bullets
            for(int j=bullets.size()-1; j>=0; j--) {
                Bullet b = bullets.get(j);
                if(d.contains(b.x, b.y)) {
                    createExplosion(d.x+20, d.y+20, 20); // BOOM
                    drones.remove(i);
                    bullets.remove(j);
                    break;
                }
            }
        }

        // Shooting
        if(space && droneTimer % 10 == 0) {
            bullets.add(new Bullet(200, HEIGHT-150, 0)); // Shoot straight right
        }
        for(int i=bullets.size()-1; i>=0; i--) {
            Bullet b = bullets.get(i);
            b.x += 20; // Fast bullets
            if(b.x > WIDTH) bullets.remove(i);
        }
    }

    void createExplosion(double x, double y, int intensity) {
        // 1. The Blast Wave (Your requested code)
        blasts.add(new Blast(x, y));

        // 2. Fire and Smoke
        for(int i=0; i<intensity; i++) {
            double ang = Math.random() * Math.PI * 2;
            double speed = Math.random() * 5;
            // Fire
            particles.add(new Particle(x, y, Math.cos(ang)*speed, Math.sin(ang)*speed, 
                40, new Color(255, (int)(Math.random()*100), 0), 6, 2));
            // Smoke
            particles.add(new Particle(x, y, Math.cos(ang)*speed*0.5, Math.sin(ang)*speed*0.5 - 2, 
                60, new Color(50, 50, 50, 150), 10, 1));
        }
    }

    public void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        if (state == State.OPEN_WORLD) {
            drawOpenWorld(g2);
        } else if (state == State.MISSION_1_RUBE) {
            drawMission1(g2);
        } else if (state == State.MISSION_2_SUBWAY) {
            drawMission2(g2);
        } else {
            g2.setColor(Color.BLACK); g2.fillRect(0,0,WIDTH,HEIGHT);
            g2.setColor(Color.GREEN); g2.setFont(new Font("Arial", Font.BOLD, 60));
            g2.drawString("ALL MISSIONS COMPLETE!", 100, 300);
        }

        // --- DRAW PARTICLES OVERLAY (Always on top) ---
        for(Blast b : blasts) {
            g2.setColor(new Color(255, 200, 50, 100)); // Blast wave color
            g2.setStroke(new BasicStroke(4));
            g2.drawOval((int)(b.x-b.r), (int)(b.y-b.r), (int)(b.r*2), (int)(b.r*2));
        }
        for(Particle p : particles) {
            g2.setColor(p.col);
            g2.fillOval((int)p.x, (int)p.y, p.size, p.size);
        }
    }

    void drawOpenWorld(Graphics2D g2) {
        g2.setColor(new Color(30, 30, 30)); g2.fillRect(0, 0, WIDTH, HEIGHT);
        
        AffineTransform old = g2.getTransform();
        g2.translate(-camX, -camY);

        // --- DRAW ROADS (Using your specific loop logic) ---
        g2.setColor(new Color(45, 45, 50));
        for (int x = 0; x < WORLD_W; x += 200) {
            g2.fillRect(x, 0, 80, WORLD_H);
            // markings
            g2.setColor(new Color(255, 255, 200));
            for (int yy = 0; yy < WORLD_H; yy += 80) g2.fillRect(x+38, yy, 4, 40);
            g2.setColor(new Color(45, 45, 50));
        }
        for (int y = 0; y < WORLD_H; y += 200) {
            g2.fillRect(0, y, WORLD_W, 80);
            g2.setColor(new Color(255, 255, 200));
            for (int xx = 0; xx < WORLD_W; xx += 80) g2.fillRect(xx, y+38, 40, 4);
            g2.setColor(new Color(45, 45, 50));
        }

        // Mission Trigger Zone
        if(!mission1Done) {
            g2.setColor(new Color(0, 100, 255, 100));
            g2.fillOval(1550, 1550, 100, 100);
            g2.setColor(Color.WHITE);
            g2.drawString("PRESS 'R' FOR HEIST", 1520, 1540);
        }

        // Player
        g2.translate(px, py);
        g2.rotate(angle);
        g2.setColor(Color.YELLOW);
        g2.fillRect(-15, -15, 30, 30); // Body
        g2.setColor(Color.BLACK);
        g2.fillRect(10, 5, 15, 5); // Gun
        
        g2.setTransform(old);
        
        // HUD
        g2.setColor(Color.WHITE);
        g2.drawString("OPEN WORLD - WASD to Move, SPACE to Fire", 20, 30);
    }

    void drawMission1(Graphics2D g2) {
        g2.setColor(new Color(20, 20, 40)); g2.fillRect(0, 0, WIDTH, HEIGHT);
        
        g2.setColor(Color.WHITE);
        g2.drawString("MISSION 1: RUBE GOLDBERG HEIST", 20, 30);
        g2.drawString("Hold SPACE to open Security Gates. Guide ball to Green Goal.", 20, 50);

        // Walls/Gates
        if(gateOpen) g2.setColor(new Color(50, 50, 50, 50)); // Transparent/Open
        else g2.setColor(Color.RED); // Solid/Laser
        
        for(Rectangle r : m1Walls) g2.fillRect(r.x, r.y, r.width, r.height);

        // Goal
        g2.setColor(Color.GREEN); g2.fill(goal);

        // Ball
        g2.setColor(Color.CYAN); g2.fillOval((int)ballX, (int)ballY, 20, 20);
    }

    void drawMission2(Graphics2D g2) {
        // Dynamic Background (Motion Blur effect)
        g2.setColor(Color.BLACK); g2.fillRect(0, 0, WIDTH, HEIGHT);
        g2.setColor(new Color(0, 255, 255, 50)); // Neon lines
        for(int i=0; i<20; i++) {
            int rx = (int)((System.currentTimeMillis()/2 + i*100) % WIDTH);
            g2.fillRect(WIDTH - rx, 0, 5, HEIGHT);
        }

        // Train
        g2.setColor(new Color(50, 50, 60));
        g2.fillRect(0, HEIGHT-150, WIDTH, 150);
        g2.setColor(Color.YELLOW);
        g2.fillRect(0, HEIGHT-140, WIDTH, 10); // Safety strip

        // Player
        g2.setColor(Color.CYAN);
        g2.fillRect(200, HEIGHT-190, 30, 40);

        // Drones
        g2.setColor(Color.RED);
        for(Rectangle d : drones) {
            g2.fillOval(d.x, d.y, d.width, d.height);
            g2.setColor(new Color(255, 0, 0, 50));
            g2.drawOval(d.x-5, d.y-5, d.width+10, d.height+10); // Glow
        }

        // Bullets
        g2.setColor(Color.YELLOW);
        for(Bullet b : bullets) g2.fillRect((int)b.x, (int)b.y, 10, 4);

        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Arial", Font.BOLD, 20));
        g2.drawString("MISSION 2: NEON SUBWAY ESCAPE", 20, 30);
        g2.drawString("DISTANCE: " + trainProgress + "m - SPACE TO SHOOT", 20, 60);
    }

    public void keyPressed(KeyEvent e) {
        int k = e.getKeyCode();
        if(k==KeyEvent.VK_W) w=true;
        if(k==KeyEvent.VK_S) s=true;
        if(k==KeyEvent.VK_A) a=true;
        if(k==KeyEvent.VK_D) d=true;
        if(k==KeyEvent.VK_SPACE) space=true;
        
        // Start Mission 1
        if(k==KeyEvent.VK_R && state==State.OPEN_WORLD && Math.hypot(px-1600, py-1600) < 100 && !mission1Done) {
            state = State.MISSION_1_RUBE;
        }
    }
    public void keyReleased(KeyEvent e) {
        int k = e.getKeyCode();
        if(k==KeyEvent.VK_W) w=false;
        if(k==KeyEvent.VK_S) s=false;
        if(k==KeyEvent.VK_A) a=false;
        if(k==KeyEvent.VK_D) d=false;
        if(k==KeyEvent.VK_SPACE) space=false;
    }
    public void keyTyped(KeyEvent e) {}

    public static void main(String[] args) {
        JFrame f = new JFrame("GTA: Neon Heist");
        f.add(new GTA_NeonHeist());
        f.pack();
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        f.setLocationRelativeTo(null);
        f.setVisible(true);
    }
}