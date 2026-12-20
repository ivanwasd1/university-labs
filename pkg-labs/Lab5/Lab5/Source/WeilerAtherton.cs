using System;
using System.Collections.Generic;

namespace Clipping
{
    // Вариант обхода Уайлера–Атертона для прямоугольного окна.
    // В точке пересечения оба контура ссылаются на один и тот же узел.
    public static class WeilerAtherton
    {
        const double E = Clip.Eps;
        class Node
        {
            public P Point;
            public List<Node> Next = new List<Node>();
            public Node(P p) { Point=p; }
        }

        class Edge
        {
            public P A,V;
            public double Length;
            public List<double> Cuts = new List<double>{0,1};
            public Edge(P a,P b) { A=a; V=b-a; Length=V.Length; }
            public void Cut(double t)
            {
                if(t*Length>E && (1-t)*Length>E) Cuts.Add(t);
            }
        }

        static double Cross(P a,P b) { return a.X*b.Y-a.Y*b.X; }
        static double Dot(P a,P b) { return a.X*b.X+a.Y*b.Y; }

        static void Split(Edge a,Edge b)
        {
            P d=b.A-a.A;
            double det=Cross(a.V,b.V);
            if(Math.Abs(det)<=E*Math.Min(a.Length,b.Length))
            {
                // У совпадающих рёбер отмечаем концы общей части.
                if(Math.Abs(Cross(d,a.V))>E*a.Length) return;
                a.Cut(Dot(d,a.V)/Dot(a.V,a.V));
                a.Cut(Dot(d+b.V,a.V)/Dot(a.V,a.V));
                b.Cut(-Dot(d,b.V)/Dot(b.V,b.V));
                b.Cut(Dot(a.V-d,b.V)/Dot(b.V,b.V));
                return;
            }
            double t=Cross(d,b.V)/det, u=Cross(d,a.V)/det;
            if(t*a.Length < -E || (t-1)*a.Length>E ||
               u*b.Length < -E || (u-1)*b.Length>E) return;
            a.Cut(t);
            b.Cut(u);
        }

        // Правило чётности одно для внешнего контура, дыр и самопересечений.
        static bool Inside(P p,List<P[]> rings,Box w,double tol)
        {
            if(p.X<w.L-tol || p.X>w.R+tol || p.Y<w.B-tol || p.Y>w.T+tol) return false;
            bool inside=false;
            foreach(P[] ring in rings)
            {
                if(ring.Length<3) continue;
                P a=ring[ring.Length-1];
                foreach(P b in ring)
                {
                    if((a.Y>p.Y+tol)!=(b.Y>p.Y+tol) &&
                       p.X+tol<a.X+(b.X-a.X)*(p.Y+tol-a.Y)/(b.Y-a.Y))
                        inside=!inside;
                    a=b;
                }
            }
            return inside;
        }

        static Node GetNode(List<Node> nodes,P p)
        {
            foreach(Node n in nodes) if(n.Point.Near(p)) return n;
            Node result=new Node(p);
            nodes.Add(result);
            return result;
        }

        static void Link(Node a,Node b,List<P[]> rings,Box w,List<Edge> edges)
        {
            if(a==b) return;
            P v=b.Point-a.Point, mid=a.Point+v*0.5;
            // Пробы по сторонам дуги определяют вход и выход даже при касании.
            double delta=Math.Min(4*E,v.Length/4);
            foreach(Edge e in edges)
            {
                double t=Dot(mid-e.A,e.V)/Dot(e.V,e.V);
                P q=e.A+e.V*Math.Max(0,Math.Min(1,t));
                double distance=(mid-q).Length;
                if(distance>E) delta=Math.Min(delta,distance/3);
            }
            P normal=new P(-v.Y,v.X)*(delta/v.Length);
            double tol=Math.Min(E,delta/4);
            bool left=Inside(mid+normal,rings,w,tol), right=Inside(mid-normal,rings,w,tol);
            if(left==right) return;
            // При обходе оставляем внутреннюю область слева.
            if(right) { Node tmp=a; a=b; b=tmp; }
            if(!a.Next.Contains(b)) a.Next.Add(b);
        }

        static Node Follow(Node prev,Node cur)
        {
            if(cur.Next.Count==1) return cur.Next[0];
            // В узле самопересечения выбираем ближайшую дугу по часовой стрелке.
            P back=prev.Point-cur.Point;
            double best=double.MaxValue;
            Node next=null;
            foreach(Node n in cur.Next)
            {
                P v=n.Point-cur.Point;
                double angle=Math.Atan2(Cross(v,back),Dot(v,back));
                if(angle < -E) angle+=2*Math.PI;
                if(angle<best) { best=angle; next=n; }
            }
            return next;
        }

        public static double Area(P[] ring)
        {
            double sum=0;
            for(int i=1;i+1<ring.Length;i++)
                sum+=Cross(ring[i]-ring[0],ring[i+1]-ring[0]);
            return sum/2;
        }

        public static List<P[]> Intersect(List<P[]> rings,Box w)
        {
            var edges=new List<Edge>();
            var contours=new List<P[]>(rings);
            contours.Add(w.Corners());
            foreach(P[] ring in contours)
                for(int i=0;i<ring.Length;i++)
                {
                    P a=ring[i], b=ring[(i+1)%ring.Length];
                    if(!a.Near(b)) edges.Add(new Edge(a,b));
                }
            for(int i=0;i<edges.Count;i++)
                for(int j=0;j<i;j++) Split(edges[i],edges[j]);

            var nodes=new List<Node>();
            foreach(Edge e in edges)
            {
                e.Cuts.Sort();
                Node a=GetNode(nodes,w.Snap(e.A));
                for(int i=1;i<e.Cuts.Count;i++)
                {
                    Node b=GetNode(nodes,w.Snap(e.A+e.V*e.Cuts[i]));
                    Link(a,b,rings,w,edges);
                    a=b;
                }
            }

            // На выходе с границы фигуры продолжаем по границе окна и наоборот.
            var result=new List<P[]>();
            foreach(Node start in nodes)
                while(start.Next.Count!=0)
                {
                    var loop=new List<P>();
                    Node prev=null, cur=start;
                    do
                    {
                        loop.Add(cur.Point);
                        Node next=prev==null ? cur.Next[0] : Follow(prev,cur);
                        cur.Next.Remove(next);
                        prev=cur;
                        cur=next;
                    } while(cur!=start && cur.Next.Count!=0);
                    P[] ring=loop.ToArray();
                    if(cur==start && Math.Abs(Area(ring))>E*E) result.Add(ring);
                }
            return result;
        }
    }
}
