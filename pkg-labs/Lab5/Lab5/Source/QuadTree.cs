using System;

namespace Clipping
{
    public class QuadTree
    {
        public const int Depth=8, Size=10000;
        const int Half=14, Travel=5;

        struct Item
        {
            public P Mid, End, Speed;
            public Line At(P phase)
            {
                P p=new P(Mid.X+Speed.X*phase.X,Mid.Y+Speed.Y*phase.Y);
                return new Line(p-End,p+End);
            }
        }

        class Node
        {
            public Box Bounds;
            public int Begin,End;
            public Node[] Children;
        }

        readonly Item[] items;
        readonly Node root;
        public QuadTree(int count)
        {
            var random=new Random(17);
            items=new Item[count];
            for(int i=0;i<count;i++)
            {
                items[i].Mid=new P(random.NextDouble()*Size,random.NextDouble()*Size);
                items[i].End=new P((2*random.NextDouble()-1)*Half,(2*random.NextDouble()-1)*Half);
                items[i].Speed=new P((2*random.NextDouble()-1)*Travel,(2*random.NextDouble()-1)*Travel);
            }
            root=Build(0,count,0,0,Size,Depth);
        }

        // Середины отрезков одной четверти лежат подряд в массиве.
        int Partition(int begin,int end,double value,bool byX)
        {
            int k=begin;
            for(int i=begin;i<end;i++)
            {
                P p=items[i].Mid;
                if((byX?p.X:p.Y)<value-Clip.Eps)
                {
                    Item t=items[i]; items[i]=items[k]; items[k]=t;
                    k++;
                }
            }
            return k;
        }

        Node Build(int begin,int end,double x,double y,double side,int depth)
        {
            const double margin=Half+Travel;
            Node n=new Node();
            n.Begin=begin;
            n.End=end;
            // Запас покрывает оба конца отрезка при любом его смещении.
            n.Bounds=new Box(x-margin,y-margin,x+side+margin,y+side+margin);
            if(depth>0 && end-begin>1)
            {
                double h=side/2;
                int m=Partition(begin,end,x+h,true);
                int l=Partition(begin,m,y+h,false), r=Partition(m,end,y+h,false);
                n.Children=new[]{Build(begin,l,x,y,h,depth-1),Build(l,m,x,y+h,h,depth-1),
                                 Build(m,r,x+h,y,h,depth-1),Build(r,end,x+h,y+h,h,depth-1)};
            }
            return n;
        }

        public struct Result
        {
            public int Checked, Rejected;
            public Stats Count;
        }

        public Result Query(Box w,P phase,int depth,bool liang,Action<Line> draw)
        {
            Result result=new Result();
            Visit(root,w,phase,depth,liang,draw,ref result);
            return result;
        }

        void Visit(Node n,Box w,P phase,int depth,bool liang,Action<Line> draw,ref Result r)
        {
            if(!n.Bounds.Overlaps(w)) return;
            if(depth>0 && n.Children!=null)
            {
                foreach(Node child in n.Children) Visit(child,w,phase,depth-1,liang,draw,ref r);
                return;
            }
            r.Checked+=n.End-n.Begin;
            for(int i=n.Begin;i<n.End;i++)
            {
                Line s=items[i].At(phase), cut;
                if(Clip.Outside(s,w)) { r.Rejected++; continue; }
                bool ok=liang ? Clip.Liang(s,w,ref r.Count,out cut) :
                                Clip.Cohen(s,w,ref r.Count,out cut);
                if(ok && draw!=null) draw(cut);
            }
        }

        public void Originals(Box view,P phase,Action<Line> draw)
        {
            Show(root,view,phase,draw);
        }
        void Show(Node n,Box view,P phase,Action<Line> draw)
        {
            if(!n.Bounds.Overlaps(view)) return;
            if(n.Children!=null)
            {
                foreach(Node child in n.Children) Show(child,view,phase,draw);
                return;
            }
            for(int i=n.Begin;i<n.End;i++)
            {
                Line s=items[i].At(phase);
                if(!Clip.Outside(s,view)) draw(s);
            }
        }

        public static P Phase(double t) { return new P(Math.Sin(2*t),Math.Cos(3*t)); }
        public static Box Window(double t)
        {
            double x=5000+205*Math.Sin(t), y=5000+104*Math.Sin(2*t);
            return new Box(x-120,y-85,x+120,y+85);
        }
    }
}
