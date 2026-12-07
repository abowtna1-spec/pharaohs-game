package com.pharaohs.game;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.Window;
import android.view.WindowManager;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.Random;

public class Main extends Activity {

    private GameView gameView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        gameView = new GameView(this);
        setContentView(gameView);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (gameView != null) gameView.resume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (gameView != null) gameView.pause();
    }

    public static class GameView extends SurfaceView implements SurfaceHolder.Callback {
        private GameThread thread;
        private final Paint paint = new Paint();
        private final Random random = new Random();
        private final ArrayList<Rect> obstacles = new ArrayList<>();
        private final ArrayList<Rect> collectibles = new ArrayList<>();
        private final Rect player = new Rect();
        private int screenW, screenH;
        private int playerX, playerY, playerSize;
        private int score = 0;
        private boolean gameOver = false;
        private long lastObstacleTime, lastCollectibleTime;
        private float obstacleSpeed = 12f;
        private float spawnInterval = 900f;
        private float collectibleInterval = 2000f;
        private volatile boolean running = false;

        public GameView(Context context) {
            super(context);
            getHolder().addCallback(this);
            setFocusable(true);
            setBackgroundColor(Color.parseColor("#FFE4B5"));
        }

        @Override
        public void surfaceCreated(SurfaceHolder holder) {
            screenW = getWidth();
            screenH = getHeight();
            if (screenW == 0 || screenH == 0) {
                screenW = 720;
                screenH = 1280;
            }
            playerSize = Math.max(40, Math.min(screenW, screenH) / 10);
            playerX = screenW / 2 - playerSize / 2;
            playerY = screenH - playerSize - 40;
            player.set(playerX, playerY, playerX + playerSize, playerY + playerSize);
            lastObstacleTime = System.currentTimeMillis();
            lastCollectibleTime = System.currentTimeMillis();
            startThread();
        }

        @Override
        public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
            if (width > 0 && height > 0) {
                screenW = width;
                screenH = height;
            }
        }

        @Override
        public void surfaceDestroyed(SurfaceHolder holder) {
            stopThread();
        }

        private synchronized void startThread() {
            if (thread != null && thread.isAlive()) return;
            running = true;
            thread = new GameThread(getHolder(), this);
            thread.setRunning(true);
            thread.start();
        }

        private synchronized void stopThread() {
            running = false;
            if (thread != null) {
                thread.setRunning(false);
                try { thread.join(1000); } catch (InterruptedException ignored) {}
                thread = null;
            }
        }

        public void resume() {
            if (getHolder().getSurface().isValid()) startThread();
        }

        public void pause() {
            stopThread();
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                float x = event.getX();
                if (gameOver) {
                    resetGame();
                    return true;
                }
                if (x < screenW / 2) {
                    playerX -= playerSize * 2;
                } else {
                    playerX += playerSize * 2;
                }
                if (playerX < 0) playerX = 0;
                if (playerX > screenW - playerSize) playerX = screenW - playerSize;
                player.set(playerX, playerY, playerX + playerSize, playerY + playerSize);
            }
            return true;
        }

        private void resetGame() {
            obstacles.clear();
            collectibles.clear();
            score = 0;
            gameOver = false;
            obstacleSpeed = 12f;
            spawnInterval = 900f;
            playerX = screenW / 2 - playerSize / 2;
            player.set(playerX, playerY, playerX + playerSize, playerY + playerSize);
            lastObstacleTime = System.currentTimeMillis();
            lastCollectibleTime = System.currentTimeMillis();
        }

        public void update() {
            if (gameOver) return;
            long now = System.currentTimeMillis();

            if (now - lastObstacleTime > (long) spawnInterval) {
                int ox = random.nextInt(Math.max(1, screenW - playerSize));
                Rect r = new Rect(ox, -playerSize, ox + playerSize, 0);
                obstacles.add(r);
                lastObstacleTime = now;
                if (spawnInterval > 400) spawnInterval -= 10;
                if (obstacleSpeed < 25) obstacleSpeed += 0.2f;
            }

            if (now - lastCollectibleTime > (long) collectibleInterval) {
                int cx = random.nextInt(Math.max(1, screenW - playerSize));
                Rect c = new Rect(cx, -playerSize, cx + playerSize, 0);
                collectibles.add(c);
                lastCollectibleTime = now;
            }

            Iterator<Rect> it = obstacles.iterator();
            while (it.hasNext()) {
                Rect r = it.next();
                r.top += (int) obstacleSpeed;
                r.bottom += (int) obstacleSpeed;
                if (Rect.intersects(player, r)) {
                    gameOver = true;
                }
                if (r.top > screenH) {
                    it.remove();
                    score += 10;
                }
            }

            Iterator<Rect> cit = collectibles.iterator();
            while (cit.hasNext()) {
                Rect c = cit.next();
                c.top += (int) (obstacleSpeed * 0.8f);
                c.bottom += (int) (obstacleSpeed * 0.8f);
                if (Rect.intersects(player, c)) {
                    score += 50;
                    cit.remove();
                } else if (c.top > screenH) {
                    cit.remove();
                }
            }
        }

        public void draw(Canvas canvas) {
            if (canvas == null) return;
            canvas.drawColor(Color.parseColor("#FFE4B5"));

            paint.setColor(Color.parseColor("#FFD700"));
            canvas.drawCircle(screenW - 100, 100, 60, paint);

            paint.setColor(Color.parseColor("#CD853F"));
            Path path = new Path();
            path.moveTo(0, screenH);
            path.lineTo(screenW / 4, screenH / 3);
            path.lineTo(screenW / 2, screenH);
            path.close();
            canvas.drawPath(path, paint);

            paint.setColor(Color.parseColor("#DEB887"));
            path.reset();
            path.moveTo(screenW / 2, screenH);
            path.lineTo(screenW * 3 / 4, screenH / 4);
            path.lineTo(screenW, screenH);
            path.close();
            canvas.drawPath(path, paint);

            paint.setColor(Color.parseColor("#FFD700"));
            canvas.drawRect(player, paint);

            paint.setColor(Color.parseColor("#1E90FF"));
            Rect headdress = new Rect(player.left, player.top - playerSize / 4, player.right, player.top);
            canvas.drawRect(headdress, paint);

            paint.setColor(Color.BLACK);
            canvas.drawCircle(player.left + playerSize / 4, player.top + playerSize / 3, playerSize / 12, paint);
            canvas.drawCircle(player.right - playerSize / 4, player.top + playerSize / 3, playerSize / 12, paint);

            paint.setColor(Color.parseColor("#8B4513"));
            for (Rect r : obstacles) {
                canvas.drawRect(r, paint);
                paint.setColor(Color.BLACK);
                canvas.drawRect(r.left + 4, r.top + 4, r.right - 4, r.top + 8, paint);
                paint.setColor(Color.parseColor("#8B4513"));
            }

            paint.setColor(Color.parseColor("#FFD700"));
            for (Rect c : collectibles) {
                canvas.drawRect(c, paint);
                paint.setColor(Color.parseColor("#FFE4B5"));
                canvas.drawCircle(c.centerX(), c.centerY(), c.width() / 4, paint);
                paint.setColor(Color.parseColor("#FFD700"));
            }

            paint.setColor(Color.BLACK);
            paint.setTextSize(60);
            paint.setTextAlign(Paint.Align.LEFT);
            canvas.drawText("النقاط: " + score, 40, 80, paint);

            if (gameOver) {
                paint.setColor(Color.parseColor("#8B0000"));
                paint.setTextSize(100);
                paint.setTextAlign(Paint.Align.CENTER);
                canvas.drawText("انتهت اللعبة", screenW / 2, screenH / 2, paint);
                paint.setTextSize(50);
                canvas.drawText("اضغط لإعادة البدء", screenW / 2, screenH / 2 + 80, paint);
            }
        }

        private static class GameThread extends Thread {
            private final SurfaceHolder surfaceHolder;
            private final GameView gameView;
            private volatile boolean running = false;

            public GameThread(SurfaceHolder surfaceHolder, GameView gameView) {
                this.surfaceHolder = surfaceHolder;
                this.gameView = gameView;
            }

            public void setRunning(boolean running) {
                this.running = running;
            }

            @Override
            public void run() {
                Canvas canvas;
                long lastTime = System.nanoTime();
                double nsPerFrame = 1_000_000_000.0 / 60.0;
                while (running) {
                    canvas = null;
                    try {
                        canvas = surfaceHolder.lockCanvas();
                        if (canvas != null) {
                            synchronized (surfaceHolder) {
                                gameView.update();
                                gameView.draw(canvas);
                            }
                        }
                    } finally {
                        if (canvas != null) {
                            surfaceHolder.unlockCanvasAndPost(canvas);
                        }
                    }
                    long now = System.nanoTime();
                    long wait = (long) (nsPerFrame - (now - lastTime));
                    if (wait > 0) {
                        try {
                            Thread.sleep(wait / 1_000_000);
                        } catch (InterruptedException e) {
                        }
                    }
                    lastTime = System.nanoTime();
                }
            }
        }
    }
}
", "message": "fix: thread lifecycle + icon + non-black surface", "path": "src/com/pharaohs/game/Main.java", "repo": "abowtna1-spec/pharaohs-game"}