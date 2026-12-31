"""시간대별 모의 전력요금을 Wh 정수로 합산한다. 실제 전력 계약과 무관하다."""


def tariff(hour):
    """한국시간 기준 실습 단가다. 22시부터 다음날 8시까지는 경부하다."""
    if not 0<=hour<24:
        raise ValueError("시각")
    return 90 if hour<8 or hour>=22 else 210 if 12<=hour<17 else 145


def meter(loads,hour,backup=False):
    """포장량에 따라 15분 가동 구간을 배정하고 동시 운전 최대 전력을 잰다."""
    if len(loads)!=2 or any(q<0 for q in loads):
        raise ValueError("투입량")
    slots=[(q+999)//1000 for q in loads]
    samples=[]
    for i in range(max(slots)):
        power=[w if i<n else 0 for w,n in zip((4000,2600),slots)]
        if backup:
            power=[w*6//5 for w in power]
        h=(hour+i//4)%24
        samples.append(dict(hour=h,watts=sum(power),wh=sum(power)//4,
                            lines=[w//4 for w in power],price=tariff(h)))
    total=sum(s["wh"] for s in samples)
    won=(sum(s["wh"]*s["price"] for s in samples)+500)//1000
    peak=max((s["watts"] for s in samples),default=0)
    return dict(wh=total,won=won,peak=peak,alarm=peak>7000,
                lines=[sum(s["lines"][i] for s in samples) for i in (0,1)],slots=len(samples))


def compare(loads,hour,backup=False,good=None):
    """비용은 전체 투입 기준, 단가는 합격량 기준으로 계산한다."""
    result=meter(loads,hour,backup)
    net=sum(loads if good is None else good)
    return dict(**result,perKg=round(result["won"]*1000/net,2) if net else None,
                night=meter(loads,22,backup)["won"],day=meter(loads,13,backup)["won"])
