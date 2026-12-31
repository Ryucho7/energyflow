"""EnergyFlow의 정상 결과와 격리·재처리 경계를 합성 데이터로 검증한다."""
import sys,pathlib,unittest
sys.path.insert(0,str(pathlib.Path(__file__).resolve().parents[1]/"src"))
from energy import *


class Cases(unittest.TestCase):
    def test_meter(self):
        normal=compare([1000,500],13)
        self.assertEqual([normal[k] for k in ("wh","peak","won")],[1650,6600,347])
        self.assertTrue(meter([500,500],8,True)["alarm"])
        self.assertIsNone(compare([0,0],13)["perKg"])

    def test_boundary(self):
        self.assertEqual([tariff(x) for x in (7,8,12,17,22)],[90,145,210,145,90])
        self.assertEqual(meter([5000,0],16)["won"],985)
        self.assertEqual(meter([5000,0],23)["won"],450)
