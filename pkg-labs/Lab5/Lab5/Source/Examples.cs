using System;
using System.Collections.Generic;
using System.Globalization;
using System.IO;

namespace Clipping
{
    public class Examples
    {
        public static readonly string[] Names={
            "Отрезки","Граничные случаи","Выпуклый многоугольник","Две части",
            "Отверстие","Самопересечение","Через вершины","500 000 отрезков","Из файла"
        };
        public Box Window=new Box(-4,-3,4,3);
        public List<Line> Lines=new List<Line>();
        public List<P[]> Rings=new List<P[]>();

        void Polygon(params double[] xy)
        {
            P[] ring=new P[xy.Length/2];
            for(int i=0;i<ring.Length;i++) ring[i]=new P(xy[2*i],xy[2*i+1]);
            Rings.Add(ring);
        }

        public Examples(int scene)
        {
            switch(scene)
            {
                case 0:
                    Lines.Add(new Line(-8,-4,8,4));
                    Lines.Add(new Line(-3,2,1,1));
                    Lines.Add(new Line(2,-5,2,5));
                    Lines.Add(new Line(-7,1,-5,4));
                    break;
                case 1:
                    Lines.Add(new Line(-7,3,7,3));
                    foreach(P p in Window.Corners()) Lines.Add(new Line(p,p));
                    Lines.Add(new Line(-6,4,6,4));
                    Lines.Add(new Line(-6,-1,-2,-5));
                    Lines.Add(new Line(0,1,0,1));
                    Lines.Add(new Line(6,-2,6,-2));
                    break;
                case 2: Polygon(-7,-1,-2,-5,5,-2,3,4,-1,5); break;
                case 3: Polygon(-6,-5,6,-5,6,5,2,5,2,-4,-2,-4,-2,5,-6,5); break;
                case 4:
                    Polygon(-6,-4,6,-4,6,4,-6,4);
                    Polygon(-2,-1,2,-1,2,1,-2,1);
                    break;
                case 5: Polygon(-5,-4,5,4,-5,4,5,-4); break;
                case 6: Polygon(-8,-6,8,6,-8,6); break;
                case 7: Window=QuadTree.Window(0); break;
            }
        }

        static double Number(string s)
        {
            double x;
            if(!double.TryParse(s.Replace(',','.'),NumberStyles.Float,CultureInfo.InvariantCulture,out x)
                || double.IsNaN(x) || Math.Abs(x)>10000000)
                throw new FormatException("Проверьте координаты. Допустимы числа от −10⁷ до 10⁷.");
            return x;
        }

        public static Examples Load(string path)
        {
            string[] words=File.ReadAllText(path).Split((char[])null,StringSplitOptions.RemoveEmptyEntries);
            int n;
            if(words.Length==0 || !int.TryParse(words[0],out n) || n<0 || words.Length!=4L*n+5)
                throw new FormatException("Нужны число отрезков, 4 координаты на каждый отрезок и 4 границы окна.");
            var data=new Examples(8);
            for(int i=1;i<words.Length;i+=4)
            {
                double x=Number(words[i]), y=Number(words[i+1]), u=Number(words[i+2]), v=Number(words[i+3]);
                if(i+4<words.Length) data.Lines.Add(new Line(x,y,u,v));
                else data.Window=new Box(x,y,u,v);
            }
            if(data.Window.W<=Clip.Eps || data.Window.H<=Clip.Eps)
                throw new FormatException("Последняя строка должна задавать прямоугольник xmin ymin xmax ymax.");
            return data;
        }
    }
}
