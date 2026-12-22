package dev.linkkit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * Icones do kit: vetoriais desenhados no Canvas, sem assets nem AndroidX.
 * Cada glifo e' um traco de uma cor so' (por padrao o azul do acento), em
 * caixa 24x24 escalada para o View.
 */
public class Glyph extends View {

    public static final int LINK = 0;
    public static final int GLOBE = 1;
    public static final int RENDER = 2;
    public static final int CLIP = 3;
    public static final int BACK = 4;
    public static final int ROUTE = 5;
    public static final int SEARCH = 6;
    public static final int BOLT = 7;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int kind;

    public Glyph(Context c, int kind, int color) {
        super(c);
        this.kind = kind;
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float s = Math.min(w, h) / 24f;
        c.save();
        c.translate((w - 24f * s) / 2f, (h - 24f * s) / 2f);
        c.scale(s, s);
        p.setStrokeWidth(2.1f);
        switch (kind) {
            case LINK:
                link(c);
                break;
            case GLOBE:
                globe(c);
                break;
            case RENDER:
                render(c);
                break;
            case CLIP:
                clip(c);
                break;
            case BACK:
                c.drawLine(14.5f, 6f, 8.5f, 12f, p);
                c.drawLine(8.5f, 12f, 14.5f, 18f, p);
                break;
            case ROUTE:
                route(c);
                break;
            case SEARCH:
                c.drawCircle(10.5f, 10.5f, 5.8f, p);
                c.drawLine(15f, 15f, 20f, 20f, p);
                break;
            case BOLT:
                Path b = new Path();
                b.moveTo(13.5f, 3f);
                b.lineTo(5.5f, 13.5f);
                b.lineTo(11.5f, 13.5f);
                b.lineTo(10.5f, 21f);
                b.lineTo(18.5f, 10.5f);
                b.lineTo(12.5f, 10.5f);
                b.close();
                c.drawPath(b, p);
                break;
            default:
                break;
        }
        c.restore();
    }

    /** Elo de corrente: dois "C" encaixados com barra central, girados 45°. */
    private void link(Canvas c) {
        c.save();
        c.rotate(-45f, 12f, 12f);
        Path elo = new Path();
        // C esquerdo: anel por even-odd (externo menos interno, aberto no lado direito)
        elo.setFillType(Path.FillType.EVEN_ODD);
        elo.addRoundRect(new RectF(2f, 7f, 11f, 17f), 5f, 5f, Path.Direction.CW);
        elo.addRoundRect(new RectF(3.9f, 8.9f, 13f, 15.1f), 3.1f, 3.1f, Path.Direction.CCW);
        elo.addRoundRect(new RectF(13f, 7f, 22f, 17f), 5f, 5f, Path.Direction.CW);
        elo.addRoundRect(new RectF(11f, 8.9f, 20.1f, 15.1f), 3.1f, 3.1f, Path.Direction.CCW);
        elo.addRect(8f, 11f, 16f, 13f, Path.Direction.CW);
        Paint f = fill();
        c.drawPath(elo, f);
        c.restore();
    }

    private void globe(Canvas c) {
        c.drawCircle(12f, 12f, 9f, p);
        c.drawOval(new RectF(7.2f, 3f, 16.8f, 21f), p);
        c.drawLine(3f, 12f, 21f, 12f, p);
        c.drawOval(new RectF(4.6f, 6.6f, 19.4f, 17.4f), p);
    }

    /** Janela com cantos e chevrons de codigo. */
    private void render(Canvas c) {
        RectF w = new RectF(3f, 4.5f, 21f, 19.5f);
        c.drawRoundRect(w, 3.2f, 3.2f, p);
        c.drawLine(3f, 8.2f, 21f, 8.2f, p);
        c.drawCircle(6.2f, 6.35f, 0.55f, fill());
        c.drawCircle(8.2f, 6.35f, 0.55f, fill());
        c.drawLine(9.4f, 12.6f, 7.4f, 14.8f, p);
        c.drawLine(7.4f, 14.8f, 9.4f, 17f, p);
        c.drawLine(14.6f, 12.6f, 16.6f, 14.8f, p);
        c.drawLine(16.6f, 14.8f, 14.6f, 17f, p);
        c.drawLine(12.9f, 11.9f, 11.4f, 17.6f, p);
    }

    private void clip(Canvas c) {
        RectF w = new RectF(5f, 4.6f, 19f, 20.5f);
        c.drawRoundRect(w, 2.6f, 2.6f, p);
        c.drawLine(9f, 4.6f, 9f, 3.2f, p);
        c.drawLine(9f, 3.2f, 15f, 3.2f, p);
        c.drawLine(15f, 3.2f, 15f, 4.6f, p);
        c.drawLine(8.6f, 10.5f, 15.4f, 10.5f, p);
        c.drawLine(8.6f, 14f, 15.4f, 14f, p);
        c.drawLine(8.6f, 17.4f, 12.6f, 17.4f, p);
    }

    /** Rota: dois nos ligados por um arco tracejado. */
    private void route(Canvas c) {
        c.drawCircle(5.5f, 17.5f, 2.6f, p);
        c.drawCircle(18.5f, 6.5f, 2.6f, p);
        Path arc = new Path();
        arc.moveTo(7.6f, 15.6f);
        arc.cubicTo(11.5f, 13.5f, 11.2f, 8.4f, 15.8f, 7.6f);
        c.drawPath(arc, p);
    }

    private Paint fill() {
        Paint f = new Paint(p);
        f.setStyle(Paint.Style.FILL);
        return f;
    }
}
