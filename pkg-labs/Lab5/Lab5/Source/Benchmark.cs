using System;
using System.Collections.Generic;
using System.Diagnostics;

namespace Clipping
{
    public static class Benchmark
    {
        public const int Total=500000;
        const int Frames=24;

        public class Row
        {
            public int Size,Depth,Checked,Visible,Mul,Div,Steps;
            public double Milliseconds;
        }

        static Row Measure(QuadTree tree,int size,int depth)
        {
            var windows=new Box[Frames];
            var phases=new P[Frames];
            for(int i=0;i<Frames;i++)
            {
                double t=2*Math.PI*i/Frames;
                phases[i]=QuadTree.Phase(t);
                windows[i]=QuadTree.Window(t);
            }
            tree.Query(windows[0],phases[0],depth,true,null);
            var results=new QuadTree.Result[Frames];
            var time=new double[5];
            for(int k=0;k<time.Length;k++)
            {
                long start=Stopwatch.GetTimestamp();
                for(int i=0;i<Frames;i++)
                    results[i]=tree.Query(windows[i],phases[i],depth,true,null);
                time[k]=(Stopwatch.GetTimestamp()-start)*1000.0/Stopwatch.Frequency/Frames;
            }
            Array.Sort(time);
            var row=new Row {Size=size,Depth=depth,Milliseconds=time[2]};
            foreach(var r in results)
            {
                row.Checked+=r.Checked;
                row.Visible+=r.Count.Visible;
                row.Mul+=r.Count.Mul;
                row.Div+=r.Count.Div;
                row.Steps+=r.Count.Steps;
            }
            row.Checked=(row.Checked+Frames/2)/Frames;
            row.Visible=(row.Visible+Frames/2)/Frames;
            row.Steps=(row.Steps+Frames/2)/Frames;
            row.Mul=(row.Mul+Frames/2)/Frames;
            row.Div=(row.Div+Frames/2)/Frames;
            return row;
        }

        public static List<Row> Run(QuadTree tree)
        {
            var table=new List<Row>();
            for(int depth=0;depth<=QuadTree.Depth;depth+=2)
                table.Add(Measure(tree,Total,depth));
            for(int size=100000;size<Total;size+=100000)
                table.Add(Measure(new QuadTree(size),size,QuadTree.Depth));
            return table;
        }
    }
}
