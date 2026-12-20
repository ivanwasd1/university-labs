using System;
using System.Collections.Generic;

namespace Lab6
{
    public struct Face
    {
        public int A,B,C;
        public Face(int a,int b,int c) { A=a; B=b; C=c; }
    }
    public struct Edge
    {
        public int A,B;
        public Edge(int a,int b) { A=a; B=b; }
    }

    public class Mesh
    {
        public Vec[] Vertices;
        public readonly List<Face> Triangles=new List<Face>();
        public readonly List<Edge> Edges=new List<Edge>();
        public readonly List<Edge> Frame=new List<Edge>();
        public string Description;
        public bool Closed;
        public int Euler { get { return Vertices.Length-Edges.Count+Triangles.Count; } }

        public static Mesh Letter()
        {
            Vec[] outer={
                new Vec(66,42,0),new Vec(62,63,0),new Vec(49,80,0),new Vec(25,89,0),
                new Vec(-59,89,0),new Vec(-59,-89,0),new Vec(-25,-89,0),new Vec(-25,-7,0),
                new Vec(25,-7,0),new Vec(49,1,0),new Vec(62,19,0)
            };
            Vec[] hole={
                new Vec(33,42,0),new Vec(29,53,0),new Vec(17,60,0),new Vec(-25,60,0),
                new Vec(-25,22,0),new Vec(17,22,0),new Vec(29,29,0)
            };
            var mesh=new Mesh();
            mesh.Description="Буква Р     •     Толщина 36     •     Внешний контур 11 вершин, внутренний 7";
            mesh.Extrude(outer,hole,36,0,1,1);
            return mesh;
        }

        public static Mesh Flange(int seed,int layers)
        {
            Random rnd=new Random(seed);
            int n=rnd.Next(5,9), m=rnd.Next(3,7);
            int outerR=100, innerR=rnd.Next(55,76), holeR=rnd.Next((int)(0.42*innerR),(int)(0.57*innerR)+1);
            int dx=rnd.Next(-10,11), dy=rnd.Next(-10,11);
            if(dx==0 && dy==0) dx=5;
            int h=rnd.Next(40,81), twist=rnd.Next(15,46);
            double taper=rnd.Next(75,96)/100.0;
            Vec[] outer=new Vec[2*n], hole=new Vec[m];
            for(int i=0;i<2*n;i++)
            {
                double a=i*Math.PI/n, r=i%2==0 ? outerR : innerR;
                outer[i]=new Vec(r*Math.Cos(a),r*Math.Sin(a),0);
            }
            for(int i=0;i<m;i++)
            {
                double a=i*2*Math.PI/m;
                hole[i]=new Vec(dx+holeR*Math.Cos(a),dy+holeR*Math.Sin(a),0);
            }
            var mesh=new Mesh();
            mesh.Description=String.Format("Зубья {0}    •    Углы паза {1}    •    R = {2} / {3}    •    r = {4}    •    Сдвиг ({5}; {6})    •    H = {7}    •    Закрутка {8}°    •    Сужение {9:0.00}",
                n,m,outerR,innerR,holeR,dx,dy,h,twist,taper);
            mesh.Extrude(outer,hole,h,twist,taper,layers);
            return mesh;
        }

        void Extrude(Vec[] outer,Vec[] hole,double height,double angle,double taper,int layers)
        {
            int size=outer.Length+hole.Length;
            Vertices=new Vec[size*(layers+1)];
            for(int j=0;j<=layers;j++)
            {
                double t=(double)j/layers,k=1+t*(taper-1);
                Mat m=Mat.Move(new Vec(0,0,t*height))*Mat.Rotate(new Vec(0,0,1),t*angle)
                      *Mat.Scale(new Vec(k,k,1));
                for(int i=0;i<size;i++)
                    Vertices[j*size+i]=m*(i<outer.Length ? outer[i] : hole[i-outer.Length]);
            }
            Walls(0,outer.Length,size,layers,false);
            Walls(outer.Length,hole.Length,size,layers,true);
            Caps(outer.Length,size,layers*size);
            CheckEdges();
        }

        void Walls(int offset,int count,int size,int layers,bool inner)
        {
            for(int i=0;i<count;i++)
            {
                int a=offset+i, b=offset+(i+1)%count;
                Frame.Add(new Edge(a,b));
                for(int j=0;j<layers;j++)
                {
                    int c=b+size, d=a+size;
                    Frame.Add(new Edge(a,d));
                    Frame.Add(new Edge(d,c));
                    if(inner)
                    {
                        Triangles.Add(new Face(a,d,b));
                        Triangles.Add(new Face(b,d,c));
                    }
                    else
                    {
                        Triangles.Add(new Face(a,b,d));
                        Triangles.Add(new Face(b,c,d));
                    }
                    a=d; b=c;
                }
            }
        }

        double Turn(int a,int b,int c)
        {
            return (Vertices[b]-Vertices[a]).Cross(Vertices[c]-Vertices[a]).Z;
        }

        bool Ear(List<int> ring,int a,int b,int c)
        {
            const double eps=1e-8;
            if(Turn(a,b,c)<=eps) return false;
            foreach(int p in ring)
                if(p!=a && p!=b && p!=c && Turn(a,b,p)>=-eps &&
                   Turn(b,c,p)>=-eps && Turn(c,a,p)>=-eps) return false;
            return true;
        }

        void Caps(int outer,int size,int back)
        {
            // Первые вершины контуров — крайние справа. Разрез между ними
            // позволяет обойти отверстие в обратную сторону без новых вершин.
            var ring=new List<int>{0,outer};
            for(int i=size-1;i>outer;i--) ring.Add(i);
            ring.Add(outer);
            for(int i=0;i<outer;i++) ring.Add(i);

            while(ring.Count>2)
            {
                int n=ring.Count;
                for(int i=0;i<n;i++)
                {
                    int a=ring[(i+n-1)%n], b=ring[i], c=ring[(i+1)%n];
                    if(!Ear(ring,a,b,c)) continue;
                    Triangles.Add(new Face(a,c,b));
                    Triangles.Add(new Face(back+a,back+b,back+c));
                    ring.RemoveAt(i);
                    break;
                }
                if(ring.Count==n) throw new InvalidOperationException("Ошибка триангуляции крышки.");
            }
        }

        // У каждого ребра замкнутой сетки два противоположных обхода.
        void CheckEdges()
        {
            var count=new Dictionary<long,int>();
            var balance=new Dictionary<long,int>();
            foreach(Face f in Triangles)
            {
                int[] v={f.A,f.B,f.C};
                for(int i=0;i<3;i++)
                {
                    int a=v[i], b=v[(i+1)%3];
                    long key=(long)Math.Min(a,b)*Vertices.Length+Math.Max(a,b);
                    if(!count.ContainsKey(key))
                    {
                        count[key]=balance[key]=0;
                        Edges.Add(new Edge(a,b));
                    }
                    count[key]++;
                    balance[key]+=a<b ? 1 : -1;
                }
            }
            Closed=Euler==0;
            foreach(long key in count.Keys)
                if(count[key]!=2 || balance[key]!=0) Closed=false;
        }
    }
}
