using System;
using System.Drawing;
using System.Drawing.Imaging;
using System.Runtime.InteropServices;

namespace Lab6
{
    // Координаты X и Y уже экранные. Чем меньше Z, тем ближе точка.
    public class Raster : IDisposable
    {
        readonly int[] pixels;
        readonly double[] depth;
        readonly Bitmap image;
        public readonly int Width,Height;

        public Raster(int width,int height)
        {
            Width=width; Height=height;
            image=new Bitmap(width,height,PixelFormat.Format32bppArgb);
            pixels=new int[width*height];
            depth=new double[pixels.Length];
        }

        public void Clear()
        {
            Array.Clear(pixels,0,pixels.Length);
            for(int i=0;i<depth.Length;i++) depth[i]=double.PositiveInfinity;
        }

        public void Triangle(Vec a,Vec b,Vec c,int color)
        {
            int left=Math.Max(0,(int)Math.Floor(Math.Min(a.X,Math.Min(b.X,c.X))));
            int right=Math.Min(Width-1,(int)Math.Ceiling(Math.Max(a.X,Math.Max(b.X,c.X))));
            int top=Math.Max(0,(int)Math.Floor(Math.Min(a.Y,Math.Min(b.Y,c.Y))));
            int bottom=Math.Min(Height-1,(int)Math.Ceiling(Math.Max(a.Y,Math.Max(b.Y,c.Y))));
            if(left>right || top>bottom) return;
            Vec u=b-a, v=c-a;
            double det=u.X*v.Y-u.Y*v.X;
            if(Math.Abs(det)<1e-10) return;

            // Барицентрические координаты в центре пикселя.
            double du=v.Y/det, dv=-u.Y/det;
            for(int y=top;y<=bottom;y++)
            {
                double s=((left+0.5-a.X)*v.Y-(y+0.5-a.Y)*v.X)/det;
                double t=((y+0.5-a.Y)*u.X-(left+0.5-a.X)*u.Y)/det;
                int pos=y*Width+left;
                for(int x=left;x<=right;x++,pos++,s+=du,t+=dv)
                {
                    if(s < -1e-9 || t < -1e-9 || s+t>1.000000001) continue;
                    double z=a.Z+s*u.Z+t*v.Z;
                    if(z<depth[pos])
                    {
                        depth[pos]=z;
                        pixels[pos]=color;
                    }
                }
            }
        }

        public void Show(Graphics g)
        {
            Rectangle rect=new Rectangle(0,0,Width,Height);
            BitmapData bits=image.LockBits(rect,ImageLockMode.WriteOnly,PixelFormat.Format32bppArgb);
            try { Marshal.Copy(pixels,0,bits.Scan0,pixels.Length); }
            finally { image.UnlockBits(bits); }
            g.DrawImageUnscaled(image,0,0);
        }
        public void Dispose() { image.Dispose(); }
    }
}
