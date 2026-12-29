import sys, unittest
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'ml-services'/'ml-service'))
from pcos.router import PcosInput,predict,health
from fastapi import HTTPException
from pydantic import ValidationError
class Tests(unittest.TestCase):
    def setUp(self):
        self.b=dict(age=25,height_cm=160,weight_kg=60,irregular_cycle=True,weight_gain=False,hair_growth=True,skin_darkening=False,hair_loss=False,pimples=True)
    def test_version(self): self.assertEqual(health()['model_version'],'pcos-lr-v4-candidate')
    def test_prediction(self): self.assertTrue(0<=predict(PcosInput(**self.b))['pcos_probability']<=1)
    def test_age(self):
        for age in (19,49):
            with self.assertRaises(HTTPException): predict(PcosInput(**(self.b|{'age':age})))
    def test_unknown(self):
        with self.assertRaises(ValidationError): PcosInput(**(self.b|{'hair_growth':None}))
    def test_extra(self):
        with self.assertRaises(ValidationError): PcosInput(**(self.b|{'extra':True}))
if __name__=='__main__':unittest.main()
