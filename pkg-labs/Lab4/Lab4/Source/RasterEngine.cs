using System;

namespace RasterLab
{
    public static class RasterEngine
    {
        // У крутых отрезков меняем оси. Движемся по ведущей оси в сторону роста.
        struct Line
        {
            public int X, Y, Length, Rise, Sign;
            bool steep;
            IRasterTarget grid;

            public Line(IRasterTarget target, int x0, int y0, int x1, int y1)
            {
                grid = target;
                steep = Math.Abs(y1 - y0) > Math.Abs(x1 - x0);
                if (steep) { Swap(ref x0, ref y0); Swap(ref x1, ref y1); }
                if (x0 > x1) { Swap(ref x0, ref x1); Swap(ref y0, ref y1); }
                X = x0; Y = y0;
                Length = x1 - x0;
                Rise = Math.Abs(y1 - y0);
                Sign = Math.Sign(y1 - y0);
            }

            public void Plot(int i, int j, double alpha)
            {
                int u = X + i, v = Y + Sign * j;
                if (steep) grid.SetPixel(v, u, alpha);
                else grid.SetPixel(u, v, alpha);
            }
        }

        static void Swap(ref int a, ref int b) { int t = a; a = b; b = t; }

        // Возвращаем число обработанных позиций, включая начальную.
        public static int StepLine(IRasterTarget grid, int x0, int y0, int x1, int y1)
        {
            var l = new Line(grid, x0, y0, x1, y1);
            if (l.Length == 0) { l.Plot(0, 0, 1); return 1; }
            int i;
            for (i = 0; i <= l.Length; i++)
            {
                double y = (double)i * l.Rise / l.Length;
                l.Plot(i, (int)Math.Round(y, MidpointRounding.AwayFromZero), 1);
            }
            return i;
        }

        public static int DDALine(IRasterTarget grid, int x0, int y0, int x1, int y1)
        {
            var l = new Line(grid, x0, y0, x1, y1);
            if (l.Length == 0) { l.Plot(0, 0, 1); return 1; }
            double dy = (double)l.Rise / l.Length, y = 0;
            int i;
            for (i = 0; i <= l.Length; i++)
            {
                // Компенсируем погрешность накопления ровно на половине шага.
                l.Plot(i, (int)Math.Round(y + 1e-9, MidpointRounding.AwayFromZero), 1);
                y += dy;
            }
            return i;
        }

        public static int BresenhamLine(IRasterTarget grid, int x0, int y0, int x1, int y1)
        {
            var l = new Line(grid, x0, y0, x1, y1);
            int d = 2 * l.Rise - l.Length, j = 0;
            int i;
            for (i = 0; i <= l.Length; i++)
            {
                l.Plot(i, j, 1);
                if (d >= 0)
                {
                    j++;
                    d -= 2 * l.Length;
                }
                d += 2 * l.Rise;
            }
            return i;
        }

        public static int WuLine(IRasterTarget grid, int x0, int y0, int x1, int y1)
        {
            var l = new Line(grid, x0, y0, x1, y1);
            if (l.Length == 0) { l.Plot(0, 0, 1); return 1; }
            // У целочисленных концов отрезка покрыта половина крайнего столбца.
            l.Plot(0, 0, 0.5);
            int steps = 1;
            for (int i = 1; i < l.Length; i++)
            {
                steps++;
                double y = (double)i * l.Rise / l.Length;
                int j = (int)y;
                double f = y - j;
                l.Plot(i, j, 1 - f);
                if (f > 0) l.Plot(i, j + 1, f);
            }
            l.Plot(l.Length, l.Rise, 0.5);
            return steps + 1;
        }

        static string Reverse(string s)
        {
            char[] a = s.ToCharArray();
            Array.Reverse(a);
            return new string(a);
        }

        public static int CastlePittewayLine(IRasterTarget grid, int x0, int y0, int x1, int y1)
        {
            var l = new Line(grid, x0, y0, x1, y1);
            int straight = l.Length - l.Rise, diagonal = l.Rise;
            if (straight == 0 || diagonal == 0)
            {
                int t;
                for (t = 0; t <= l.Length; t++) l.Plot(t, straight == 0 ? t : 0, 1);
                return t;
            }
            // S – шаг по ведущей оси, D – диагональный шаг.
            string s = "S", d = "D";
            while (straight != diagonal)
            {
                if (straight > diagonal)
                {
                    straight -= diagonal;
                    d = s + Reverse(d);
                }
                else
                {
                    diagonal -= straight;
                    s = d + Reverse(s);
                }
            }
            string block = d + Reverse(s);
            int i = 0, j = 0;
            l.Plot(0, 0, 1);
            for (int k = 0; k < straight; k++)
                foreach (char step in block)
                {
                    if (step == 'D') j++;
                    l.Plot(++i, j, 1);
                }
            return i + 1;
        }

        static void Four(IRasterTarget g, int cx, int cy, int x, int y)
        {
            g.SetPixel(cx + x, cy + y, 1);
            if (x != 0) g.SetPixel(cx - x, cy + y, 1);
            if (y != 0) g.SetPixel(cx + x, cy - y, 1);
            if (x != 0 && y != 0) g.SetPixel(cx - x, cy - y, 1);
        }

        public static int BresenhamCircle(IRasterTarget g, int cx, int cy, int radius)
        {
            if (radius < 0) throw new ArgumentOutOfRangeException("radius");
            int x = 0, y = radius, d = 3 - 2 * radius, steps = 0;
            while (x <= y)
            {
                steps++;
                Four(g, cx, cy, x, y);
                if (x != y) Four(g, cx, cy, y, x);
                if (d < 0) d += 4 * x + 6;
                else { d += 4 * (x - y) + 10; y--; }
                x++;
            }
            return steps;
        }

        // Алгоритм Питвея для эллипса с осями, параллельными X и Y.
        public static int PittewayEllipse(IRasterTarget g, int cx, int cy, int a, int b)
        {
            if (a < 0 || b < 0) throw new ArgumentOutOfRangeException("a, b");
            if (a == 0 || b == 0)
            {
                return BresenhamLine(g, cx - a, cy - b, cx + a, cy + b);
            }
            long A = (long)a * a, B = (long)b * b;
            int x = 0, y = b, steps = 0;
            long dx = 0, dy = 2 * A * b;
            // 4F(x + 1, y - 1/2). На пологой части выбираем шаг вправо или по диагонали.
            long d = 4 * B - 4 * A * b + A;
            while (dx < dy)
            {
                steps++;
                Four(g, cx, cy, x, y);
                x++; dx += 2 * B;
                if (d >= 0) { y--; dy -= 2 * A; d -= 4 * dy; }
                d += 4 * (dx + B);
            }
            // 4F(x + 1/2, y - 1). Теперь основное движение направлено вниз.
            d = B * (2*x + 1) * (2*x + 1) + 4 * A * (y - 1) * (y - 1) - 4 * A * B;
            while (y >= 0)
            {
                steps++;
                Four(g, cx, cy, x, y);
                if (y == 0) break;
                y--; dy -= 2 * A;
                if (d <= 0) { x++; dx += 2 * B; d += 4 * dx; }
                d += 4 * (A - dy);
            }
            // Для очень плоского эллипса последняя строка может занять несколько клеток.
            while (x < a)
            {
                steps++;
                Four(g, cx, cy, ++x, 0);
            }
            return steps;
        }
    }
}
