using System;

namespace RasterLab
{
    public static class Benchmark
    {
        public delegate int Draw(IRasterTarget grid, int x, int y, int u, int v);

        public static readonly string[] Names = {
            "Пошаговый", "ЦДА", "Брезенхем · отрезок", "Ву", "Кастл–Питвей",
            "Брезенхем · окружность", "Питвей · эллипс"
        };
        public static readonly Draw[] Methods = {
            RasterEngine.StepLine, RasterEngine.DDALine, RasterEngine.BresenhamLine,
            RasterEngine.WuLine, RasterEngine.CastlePittewayLine,
            (g, x, y, r, unused) => RasterEngine.BresenhamCircle(g, x, y, r),
            RasterEngine.PittewayEllipse
        };

        public class Series
        {
            public string Axis;
            public int First, Last;
            public int[] Values;
            public long[,] Steps = new long[Names.Length, 5];
            public long[,] Writes = new long[Names.Length, 5];

            public Series(string axis, int first, int last, int[] values)
            {
                Axis = axis; First = first; Last = last; Values = values;
            }
        }

        public static Series[] CreateSeries()
        {
            return new[] {
                new Series("Отрезки, тыс.", 0, 4, new[] {20, 40, 60, 80, 100}),
                new Series("Длина в клетках", 0, 4, new[] {16, 48, 80, 112, 144}),
                new Series("Кривые, тыс.", 5, 6, new[] {10, 20, 30, 40, 50})
            };
        }

        struct End { public int X, Y; }

        // В каждом блоке из восьми лучей по одному направлению из каждого октанта.
        static End[] Fan(int count, int length)
        {
            var random = new Random(1704);
            var data = new End[count];
            for (int i = 0; i < count; i++)
            {
                double angle = ((i % 8) + 0.08 + 0.84 * random.NextDouble()) * Math.PI / 4;
                int r = length == 0 ? random.Next(24, 161) : length;
                data[i].X = (int)Math.Round(r * Math.Cos(angle));
                data[i].Y = (int)Math.Round(r * Math.Sin(angle));
            }
            return data;
        }

        static End[] Curves()
        {
            var random = new Random(2704);
            var data = new End[50000];
            for (int i = 0; i < data.Length; i++)
            {
                data[i].X = random.Next(4, 97);
                data[i].Y = random.Next(4, 97);
            }
            return data;
        }

        public static Series[] Run(Action<int> progress)
        {
            var series = CreateSeries();
            var grid = new VirtualGrid(160);
            End[] fan = Fan(100000, 0), curves = Curves();
            int done = 0, total = 0;
            foreach (Series s in series)
                total += (s.Last - s.First + 1) * s.Values.Length;
            foreach (Series s in series)
                for (int p = 0; p < s.Values.Length; p++)
                {
                    bool fixedLength = s == series[1];
                    End[] data = fixedLength ? Fan(20000, s.Values[p]) : (s == series[0] ? fan : curves);
                    int count = fixedLength ? data.Length : s.Values[p] * 1000;
                    // В серии по количеству достраиваем следующую часть того же набора.
                    int begin = fixedLength || p == 0 ? 0 : s.Values[p-1] * 1000;
                    for (int i = s.First; i <= s.Last; i++)
                    {
                        grid.Clear();
                        long steps = 0;
                        for (int j = begin; j < count; j++)
                            steps += Methods[i](grid, 0, 0, data[j].X, data[j].Y);
                        s.Steps[i,p] = steps + (begin == 0 ? 0 : s.Steps[i,p-1]);
                        s.Writes[i,p] = grid.Writes + (begin == 0 ? 0 : s.Writes[i,p-1]);
                        if (progress != null) progress(++done * 100 / total);
                    }
                }
            return series;
        }
    }
}
