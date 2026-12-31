package flow;

import java.util.*;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** 두 공정의 동시 전력과 요금 원본을 Redis에서 집계한다. */
@SpringBootApplication
@RestController
public class EnergyLab {
    private final StringRedisTemplate redis;
    public EnergyLab(StringRedisTemplate redis){this.redis=redis;}

    /** 외부 전력망과 연결되지 않는 합성 계측 서버를 시작한다. */
    public static void main(String[] args){SpringApplication.run(EnergyLab.class,args);}

    /** 한 작업의 15분 구간에 두 설비의 평균 W를 함께 기록한다. */
    public record Slot(UUID job,int index,int hour,int roast,int mill){}

    /** 순번별 중복 검사와 누적 및 최고치를 단일 스크립트로 처리한다. */
    private static final DefaultRedisScript<Long> ADD=new DefaultRedisScript<>("""
        local old=redis.call('HGET',KEYS[1],ARGV[1])
        if old then
            if old==ARGV[2] then return 0 end
            return -1
        end
        redis.call('HSET',KEYS[1],ARGV[1],ARGV[2])
        redis.call('HINCRBY',KEYS[1],'wh',ARGV[3])
        redis.call('HINCRBY',KEYS[1],'milliwon',ARGV[4])
        local peak=tonumber(redis.call('HGET',KEYS[1],'peak') or '0')
        if tonumber(ARGV[5])>peak then redis.call('HSET',KEYS[1],'peak',ARGV[5]) end
        return 1
        """,Long.class);

    /** 실습은 한국시간 정각에 시작하며 4로 나누어지는 정격 전력을 사용한다. */
    @PostMapping("/slot")
    public Map<String,Object> add(@RequestBody Slot s){
        if(s.job()==null || s.index()<0 || s.index()>=4096 || s.hour()<0 || s.hour()>23
                || s.roast()<0 || s.mill()<0 || s.roast()>20000 || s.mill()>20000
                || s.roast()%4!=0 || s.mill()%4!=0)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        int price=(s.hour()<8||s.hour()>=22)?90:(s.hour()>=12&&s.hour()<17)?210:145;
        int watts=s.roast()+s.mill(),wh=watts/4;
        String key="power:"+s.job();
        Long result=redis.execute(ADD,List.of(key),"slot:"+s.index(),s.hour()+":"+s.roast()+":"+s.mill(),
                String.valueOf(wh),String.valueOf(wh*price),String.valueOf(watts));
        if(result==null || result<0)throw new ResponseStatusException(HttpStatus.CONFLICT);
        return Map.of("created",result==1,"totals",redis.opsForHash().multiGet(key,List.of("wh","milliwon","peak")));
    }
}
