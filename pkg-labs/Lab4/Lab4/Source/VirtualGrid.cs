using System;

namespace RasterLab
{
    public interface IRasterTarget
    {
        void SetPixel(int x, int y, double intensity);
    }

    public sealed class VirtualGrid : IRasterTarget
    {
        readonly double[,] pixels;
        readonly int radius;
        public long Writes { get; private set; }

        public VirtualGrid(int radius)
        {
            this.radius = radius;
            pixels = new double[2 * radius + 1, 2 * radius + 1];
        }

        public void Clear()
        {
            Array.Clear(pixels, 0, pixels.Length);
            Writes = 0;
        }

        public void SetPixel(int x, int y, double intensity)
        {
            if (x < -radius || x > radius || y < -radius || y > radius) return;
            // При наложении фигур учитываем каждое обращение к клетке.
            Writes++;
            int row = radius - y, col = x + radius;
            if (intensity > pixels[row, col]) pixels[row, col] = intensity;
        }

        public double GetPixel(int x, int y)
        {
            if (x < -radius || x > radius || y < -radius || y > radius) return 0;
            return pixels[radius - y, x + radius];
        }
    }
}
