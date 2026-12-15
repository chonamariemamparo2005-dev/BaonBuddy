import sqlite3,sys,json,base64
db=sqlite3.connect(':memory:',isolation_level=None)
for line in sys.stdin:
    sql,args=json.loads(line)
    args=[base64.b64decode(i['blob']) if isinstance(i,dict) else i for i in args]
    rows=db.execute(sql,args).fetchall()
    print(json.dumps(rows,default=lambda b:base64.b64encode(b).decode()),flush=True)
