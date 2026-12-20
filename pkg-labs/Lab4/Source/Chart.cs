using System;
using System.Drawing;
using System.Windows.Forms;

namespace RasterLab
{
    public class Chart : Control
    {
        public Benchmark.Series[] Data;
        public int Index;
        public bool ShowWrites;

        // Если все пять значений совпали, в таблице используем один цвет.
        static int ColorIndex(long[,] data, int first, int row)
        {
            for (int i = first; i < row; i++)
            {
                int k = 0;
                while (k < data.GetLength(1) && data[row,k] == data[i,k]) k++;
                if (k == data.GetLength(1)) return i;
            }
            return row;
        }

        static readonly Color[] Colors = {
            Color.FromArgb(109, 85, 176), Color.FromArgb(193, 83, 24), Color.FromArgb(0, 119, 112),
            Color.FromArgb(38, 98, 175), Color.FromArgb(175, 47, 106),
            Color.FromArgb(0, 119, 112), Color.FromArgb(109, 85, 176)
        };
        static readonly string[] Descriptions = {
            "Отрезки из центра, длина 24–160 клеток. Все восемь октантов.",
            "По 20 000 отрезков на каждую длину. Концы округлены до узлов сетки.",
            "Одинаковое количество фигур каждого вида. Радиусы и полуоси от 4 до 96."
        };

        public Chart()
        {
            DoubleBuffered = true;
            BackColor = Color.White;
        }

        // Соединяем точки графика тем же алгоритмом Брезенхема.
        class Plot : IRasterTarget
        {
            public Graphics G;
            public Brush Ink;
            public void SetPixel(int x, int y, double alpha) { G.FillRectangle(Ink, x-1, y-1, 2, 2); }
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            var g = e.Graphics;
            using (var ink = new SolidBrush(ForeColor))
            using (var guide = new SolidBrush(Color.FromArgb(221, 229, 235)))
            using (var bold = new Font(Font, FontStyle.Bold))
            using (var center = new StringFormat { Alignment = StringAlignment.Center })
            using (var right = new StringFormat { Alignment = StringAlignment.Far })
            {
                g.DrawString(Descriptions[Index], bold, ink, 20, 13);
                if (Data == null)
                {
                    g.DrawString("Нажмите «Посчитать» для построения графиков.", Font, ink, Width/2, Height/2-22, center);
                    g.DrawString("100 000 отрезков, 50 000 окружностей и 50 000 эллипсов.", Font, ink, Width/2, Height/2+6, center);
                    return;
                }
                Benchmark.Series s = Data[Index];
                long[,] data = ShowWrites ? s.Writes : s.Steps;
                double peak = 0;
                foreach (long t in data) peak = Math.Max(peak, t);
                double step = Math.Max(1, Math.Ceiling(peak/500000)*100);
                int tx = 52, ty = 77, end = Width-45, baseY = Height-(s.Last-s.First+1)*26-85;
                int tableY = baseY+48;
                g.DrawString(ShowWrites ? "Обращения, тыс." : "Шаги, тыс.", Font, ink, 18, 42);
                string hint = ShowWrites ? "Считается каждое обращение к пикселю, включая повторные." :
                    (Index == 2 ? "Один шаг даёт одну точку до отражений." :
                     "Все пять линий совпадают. Шаг — одна позиция, включая начало.");
                g.DrawString(hint, Font, ink, 184, 42);
                for (int k = 0; k <= 5; k++)
                {
                    int y = baseY - k*(baseY-ty)/5;
                    g.FillRectangle(guide, tx+18, y, end-tx-15, 1);
                    g.DrawString((k*step).ToString(), Font, ink, tx+10, y-10, right);
                }
                g.FillRectangle(guide, tx+18, ty, 1, baseY-ty);
                g.FillRectangle(guide, 16, tableY-3, Width-32, 26);
                g.DrawString(ShowWrites ? "Обращения к растру" : "Шаги построения", bold, ink, 25, tableY);
                for (int k = 0; k < 5; k++)
                {
                    int v = s.Values[k];
                    int px = tx+18+k*(end-tx-18)/4;
                    g.DrawString(v.ToString(), Font, ink, px, baseY+5, center);
                    g.DrawString(v + (Index==1 ? " кл." : " тыс."), bold, ink, 250+k*(Width-343)/4, tableY, center);
                }
                g.DrawString(s.Axis, Font, ink, Width/2, baseY+20, center);
                var plot = new Plot { G = g, Ink = ink };
                for (int i = s.First; i <= s.Last; i++)
                {
                    int row = tableY+28+26*(i-s.First);
                    int prevX = 0, prevY = 0;
                    ink.Color = Colors[ColorIndex(data, s.First, i)];
                    g.FillRectangle(ink, 25, row+5, 11, 11);
                    g.DrawString(Benchmark.Names[i], Font, ink, 43, row);
                    for (int k = 0; k < 5; k++)
                    {
                        int px = tx+18+k*(end-tx-18)/4;
                        int py = baseY-(int)Math.Round(data[i,k]*(baseY-ty)/(5000*step));
                        if (k>0) RasterEngine.BresenhamLine(plot, prevX, prevY, px, py);
                        g.FillRectangle(ink, px-3, py-3, 6, 6);
                        g.DrawString(data[i,k].ToString("N0", System.Globalization.CultureInfo.GetCultureInfo("ru-RU")), Font, ink, 250+k*(Width-343)/4, row, center);
                        prevX = px; prevY = py;
                    }
                }
            }
        }
    }
}
