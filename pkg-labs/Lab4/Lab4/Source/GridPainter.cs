using System;
using System.Drawing;
using System.Windows.Forms;

namespace RasterLab
{
    public class GridPainter : Control
    {
        public VirtualGrid Grid = new VirtualGrid(200);
        public int ScalePx = 32;
        public Action<Point, Point> Selection;
        public Action<string> CellInfo;
        public Action<int> Zoom;
        Point start;

        public GridPainter()
        {
            DoubleBuffered = true;
            BackColor = Color.White;
            Cursor = Cursors.Cross;
        }

        Point Cell(Point p)
        {
            return new Point((int)Math.Floor((p.X - Width/2 + ScalePx/2) / (double)ScalePx),
                             -(int)Math.Floor((p.Y - Height/2 + ScalePx/2) / (double)ScalePx));
        }

        protected override void OnMouseDown(MouseEventArgs e)
        {
            base.OnMouseDown(e);
            Focus();
            if (e.Button == MouseButtons.Left) start = Cell(e.Location);
        }

        protected override void OnMouseMove(MouseEventArgs e)
        {
            base.OnMouseMove(e);
            Point p = Cell(e.Location);
            if (e.Button == MouseButtons.Left && Capture) Selection(start, p);
            CellInfo(String.Format("({0}, {1})     α = {2:0.000}", p.X, p.Y, Grid.GetPixel(p.X, p.Y)));
        }

        protected override void OnMouseUp(MouseEventArgs e)
        {
            base.OnMouseUp(e);
            if (e.Button == MouseButtons.Left)
            {
                Point end = Cell(e.Location);
                Capture = false;
                Selection(start, end);
            }
        }

        protected override void OnMouseWheel(MouseEventArgs e)
        {
            base.OnMouseWheel(e);
            Zoom(Math.Sign(e.Delta));
        }

        protected override void OnMouseLeave(EventArgs e)
        {
            base.OnMouseLeave(e);
            CellInfo("");
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            var g = e.Graphics;
            int s = ScalePx, cx = Width/2, cy = Height/2;
            int nx = cx/s+1, ny = cy/s+1;
            int gap = s >= 8 ? 1 : 0;
            using (var lines = new SolidBrush(Color.FromArgb(222, 230, 236)))
            using (var axis = new SolidBrush(Color.FromArgb(93, 115, 135)))
            using (var ink = new SolidBrush(Color.FromArgb(6, 124, 126)))
            using (var label = new Font(Font.FontFamily, 9))
            {
                int tick = s >= 32 ? 1 : s >= 16 ? 2 : s >= 7 ? 5 : s >= 4 ? 10 : s >= 2 ? 20 : 50;
                // Когда клетки слишком малы, оставляем сетку по делениям шкалы.
                int interval = gap > 0 ? 1 : tick;
                for (int x = -nx; x <= nx; x++)
                    if (x % interval == 0)
                        g.FillRectangle(lines, cx + x*s - gap*(s/2), 0, 1, Height);
                for (int y = -ny; y <= ny; y++)
                    if (y % interval == 0)
                        g.FillRectangle(lines, 0, cy + y*s - gap*(s/2), Width, 1);
                g.FillRectangle(axis, cx, 0, 1, Height-21);
                g.FillRectangle(axis, 24, cy, Width-24, 1);
                for (int x = -nx; x <= nx; x++)
                {
                    int px = cx + x*s;
                    if (x % tick != 0 || px < 28 || px >= Width-22) continue;
                    string t = x.ToString();
                    g.FillRectangle(axis, px, cy-3, 1, 7);
                    g.DrawString(t, label, axis, px - g.MeasureString(t,label).Width/2, Height-21);
                }
                for (int y = -ny; y <= ny; y++)
                {
                    int py = cy - y*s;
                    if (y % tick != 0 || py < 16 || py >= Height-24) continue;
                    g.FillRectangle(axis, cx-3, py, 7, 1);
                    g.DrawString(y.ToString(), label, axis, 3, py-8);
                }
                g.DrawString("X", Font, axis, Width-23, cy-24);
                g.DrawString("Y", Font, axis, cx+6, 3);
                // Каждая ячейка отображает ровно одно значение из массива.
                for (int y = -Math.Min(200,ny); y <= Math.Min(200,ny); y++)
                    for (int x = -Math.Min(200,nx); x <= Math.Min(200,nx); x++)
                    {
                        double value = Grid.GetPixel(x,y);
                        if (value <= 0) continue;
                        int left = cx + x*s - s/2 + gap;
                        int top = cy - y*s - s/2 + gap;
                        g.FillRectangle(Brushes.White, left, top, s-gap, s-gap);
                        ink.Color = Color.FromArgb((int)Math.Round(255 * value), 6, 124, 126);
                        g.FillRectangle(ink, left, top, s-gap, s-gap);
                    }
            }
        }
    }
}
